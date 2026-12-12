package ru.spgsroot.peachy.data.storage

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ru.spgsroot.peachy.R
import ru.spgsroot.peachy.data.downloader.ExternalDownloader
import ru.spgsroot.peachy.data.downloader.completeDownloadedVideo
import ru.spgsroot.peachy.data.repository.VideoRepository
import ru.spgsroot.peachy.domain.model.Video

/**
 * Turns a downloaded or copied file into a library video. Shared by the player, the browser and
 * incoming shares. A file whose content is already in the library is not added: it is held back and
 * reported as a [DuplicateVideoException], and the user may still add it through [addPendingAnyway].
 */
@Singleton
class VideoImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val videoRepository: VideoRepository,
    private val externalDownloader: ExternalDownloader,
    private val storageManager: InternalStorageManager,
    private val pendingDuplicates: PendingDuplicates
) {
    private val stagingDir = File(context.cacheDir, "duplicates")
    private val backgroundImports = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        // Pending duplicates live in memory only, so whatever is staged now was left by an earlier run.
        stagingDir.deleteRecursively()
    }

    /**
     * Downloads [url] and adds it to the library; a failed download or unreadable file leaves nothing behind.
     * Does its own network work on the IO dispatcher, so callers on the main thread are safe.
     */
    suspend fun importUrl(
        url: String,
        headers: Map<String, String> = emptyMap(),
        title: String? = null
    ): Result<Unit> = importUrlWithCopy(url, headers, title).map { Unit }

    /** The caller can stop waiting without cancelling a download it already confirmed. */
    internal fun startUrlImport(url: String, headers: Map<String, String>, title: String?) =
        backgroundImports.async { importUrl(url, headers, title) }

    suspend fun importUrlWithCopy(
        url: String,
        headers: Map<String, String> = emptyMap(),
        title: String? = null,
        copy: ((File) -> Unit)? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        externalDownloader
            .download(url = url, fileName = downloadFileName(url), headers = headers)
            .fold(
                onSuccess = { file -> completeDownloadedVideo(file, { persist(file, title) }, copy) },
                onFailure = { Result.failure(it) }
            )
    }

    suspend fun importUri(uri: Uri, fromPicker: Boolean = false): Result<Unit> {
        var saved: File? = null
        var persisted = false
        return try {
            withContext(Dispatchers.IO) {
                val jobContext = currentCoroutineContext()
                var title: String? = null
                val declaredSize = if (fromPicker) -1L else context.contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null
                )?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use -1L
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                        title = cursor.getString(nameIndex).substringBeforeLast('.').trim()
                    }
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else -1L
                } ?: -1L
                val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open video")
                val source = object : FilterInputStream(input) {
                    override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                        jobContext.ensureActive()
                        return super.read(bytes, offset, length)
                    }
                }
                val name = if (fromPicker) "${System.currentTimeMillis()}.mp4" else "${UUID.randomUUID()}.mp4"
                val file = storageManager.save(source, name, totalBytes = declaredSize)
                saved = file
                jobContext.ensureActive()
                withContext(NonCancellable) {
                    persist(file, title = title).also { persisted = it.isSuccess }
                }
            }.also { if (it.isFailure) saved?.let { file -> storageManager.deleteFile(file.absolutePath) } }
        } catch (cancelled: CancellationException) {
            if (persisted) {
                // Persistence is committed. Finish consuming this item without suspending, rather
                // than deleting a file still referenced by its row or re-importing it after unlock.
                Result.success(Unit)
            } else {
                saved?.let { storageManager.deleteFile(it.absolutePath) }
                throw cancelled
            }
        } catch (failure: Exception) {
            saved?.let { storageManager.deleteFile(it.absolutePath) }
            Result.failure(failure)
        }
    }

    /**
     * Adds the already saved [savedFile] to the library, deleting it when it cannot be read. A
     * duplicate is moved out of the way instead and reported as a [DuplicateVideoException].
     */
    suspend fun persist(
        savedFile: File,
        title: String? = null,
        allowDuplicate: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val hash = FileHash.sha256(savedFile)
            if (!allowDuplicate) {
                findDuplicate(savedFile, hash)?.let { existing ->
                    throw holdBack(savedFile, title, existing)
                }
            }
            val metadata = extractMetadata(savedFile)
            val video = Video(
                id = 0,
                title = title?.takeIf { it.isNotBlank() } ?: metadata.title,
                filePath = savedFile.absolutePath,
                duration = metadata.duration,
                thumbnailPath = null,
                addedAt = System.currentTimeMillis(),
                fileSize = savedFile.length(),
                isCorrupted = false,
                contentHash = hash
            )
            ensureActive()
            // Once Room starts committing, cancellation must not delete the file under a live row.
            withContext(NonCancellable) {
                if (allowDuplicate) {
                    videoRepository.insert(video)
                } else {
                    videoRepository.insertUnlessDuplicate(video)?.let { existing ->
                        throw holdBack(savedFile, title, existing)
                    }
                }
                Unit
            }
        }.onFailure {
            if (it !is DuplicateVideoException) savedFile.delete()
            if (it is CancellationException) throw it
        }
    }

    /** The user chose to keep a held-back duplicate. A no-op when it was already resolved. */
    suspend fun addPendingAnyway(id: Long): Result<Unit> = withContext(Dispatchers.IO) {
        val duplicate = pendingDuplicates.take(id) ?: return@withContext Result.success(Unit)
        val adopted = runCatching { storageManager.adopt(duplicate.file) }
            .getOrElse { duplicate.file.delete(); return@withContext Result.failure(it) }
        persist(adopted, duplicate.title, allowDuplicate = true)
    }

    fun discardPending(id: Long) {
        pendingDuplicates.take(id)?.file?.delete()
    }

    /**
     * The library video with the same content as [file] (whose hash is [hash]), or null. Videos
     * stored before hashes existed are hashed on demand, and only when their size matches, so the
     * library is never read in full.
     */
    private suspend fun findDuplicate(file: File, hash: String): Video? {
        videoRepository.findByHash(hash)?.let { return it }
        for (candidate in videoRepository.unhashedWithSize(file.length())) {
            val stored = File(candidate.filePath)
            if (!stored.isFile) continue
            val storedHash = FileHash.sha256(stored)
            if (videoRepository.setContentHash(candidate, storedHash) && storedHash == hash) return candidate
        }
        return null
    }

    /** Parks the duplicate outside the library for the user's decision; without a place to park it, it is dropped. */
    private fun holdBack(file: File, title: String?, existing: Video): DuplicateVideoException {
        val shownTitle = title?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension
        val parked = runCatching {
            stagingDir.mkdirs()
            val target = File(stagingDir, "${UUID.randomUUID()}.${file.extension.ifEmpty { "mp4" }}")
            if (!file.renameTo(target)) {
                file.copyTo(target)
                file.delete()
            }
            target
        }.getOrNull()
        if (parked != null) {
            pendingDuplicates.add(PendingDuplicate(System.nanoTime(), shownTitle, existing.title, parked))
        } else {
            file.delete()
        }
        return DuplicateVideoException(context.getString(R.string.duplicate_video_message, existing.title), existing.title)
    }

    private fun downloadFileName(url: String): String {
        val lastSegment = runCatching { Uri.parse(url).lastPathSegment.orEmpty() }
            .getOrDefault("")

        val extension = lastSegment
            .substringAfterLast('.', "mp4")
            .substringBefore('?')
            .substringBefore('#')
            .lowercase()
            .takeIf { it.matches(Regex("[a-z0-9]{1,5}")) }
            ?: "mp4"

        return "${System.currentTimeMillis()}.$extension"
    }

    private class Metadata(val title: String, val duration: Long)

    private fun extractMetadata(file: File): Metadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val duration = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
            Metadata(title = file.nameWithoutExtension, duration = duration)
        } finally {
            retriever.release()
        }
    }
}
