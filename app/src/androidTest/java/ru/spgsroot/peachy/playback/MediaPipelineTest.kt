package ru.spgsroot.peachy.playback

import android.content.ContextWrapper
import androidx.media3.common.util.UnstableApi
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import ru.spgsroot.peachy.data.db.AppDatabase
import ru.spgsroot.peachy.data.downloader.ExternalDownloader
import ru.spgsroot.peachy.data.repository.VideoRepository
import ru.spgsroot.peachy.data.storage.*
import ru.spgsroot.peachy.domain.dsp.*
import ru.spgsroot.peachy.domain.model.Video
import ru.spgsroot.peachy.playback.player.*
import ru.spgsroot.peachy.playback.queue.PlaylistManager
import ru.spgsroot.peachy.playback.timer.TimerController

@RunWith(AndroidJUnit4::class)
@androidx.annotation.OptIn(UnstableApi::class)
class MediaPipelineTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = Files.createTempDirectory(app.cacheDir.toPath(), "media-test").toFile()
    private val context = object : ContextWrapper(app) {
        override fun getCacheDir() = root
        override fun getFilesDir() = root
    }
    private val storage = InternalStorageManager(context)
    private val router = HapticInputRouter(HapticMapper(HapticRuntimeConfig()))

    @After fun cleanUp() { root.deleteRecursively() }

    // A quarter second of silent mono PCM, usable by both MediaMetadataRetriever and Media3.
    private fun clip(name: String): File {
        val data = ByteBuffer.allocate(44 + 4000).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()).putInt(4036).put("WAVEfmt ".toByteArray()).putInt(16)
            putShort(1).putShort(1).putInt(8000).putInt(16000).putShort(2).putShort(16)
            put("data".toByteArray()).putInt(4000)
        }
        return File(root, "$name.wav").apply { writeBytes(data.array()) }
    }

    @Test fun fullLengthAdvancesOnActualEnd() = runBlocking {
        val first = Video(1, "one", clip("one").path, 250, null, 0, 4044)
        val second = first.copy(id = 2, filePath = clip("two").path)
        val queue = PlaylistManager().apply { setPlaylist(listOf(first, second)); selectVideo(first) }
        val wrapper = ExoPlayerWrapper(app, AudioAnalyzer(), router)
        val timer = TimerController(queue, wrapper)
        withContext(Dispatchers.Main) {
            try {
                wrapper.getPlayer().setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, false)
                wrapper.play(first)
                timer.start(this, 300_000)
                val state = withTimeout(5000) { wrapper.state.first { it != PlayerState.Playing(first) } }
                assertEquals(PlayerState.Playing(second), state)
                assertEquals(second, queue.current())
            } finally {
                timer.stop()
                wrapper.release()
            }
        }
    }

    @Test fun releasingTwiceThenPlayingUsesANewLivePlayer() = runBlocking {
        val video = Video(1, "one", clip("one").path, 250, null, 0, 4044)
        val wrapper = ExoPlayerWrapper(app, AudioAnalyzer(), router)
        withContext(Dispatchers.Main) {
            try {
                val previous = wrapper.getPlayer()
                wrapper.release()
                wrapper.release()
                assertNotSame(previous, wrapper.getPlayer())
                wrapper.getPlayer().setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, false)
                wrapper.play(video)
                val state = withTimeout(5000) { wrapper.state.first { it !is PlayerState.Playing } }
                assertEquals(PlayerState.Idle, state)
            } finally { wrapper.release() }
        }
    }

    @Test fun concurrentImportsRequireExplicitConsentForCopies() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        try {
            val pending = PendingDuplicates()
            val importer = VideoImporter(context, VideoRepository(db.videoDao()), ExternalDownloader(context, storage), storage, pending)
            val clips = List(8) { clip("copy$it") }
            val imports = clips.map { async(Dispatchers.IO) { importer.persist(it) } }.awaitAll()
            assertEquals(1, imports.count { it.isSuccess })
            assertEquals(7, imports.count { it.exceptionOrNull() is DuplicateVideoException })
            assertEquals(7, pending.pending.value.size)
            assertEquals(1, db.videoDao().getAllNow().size)
            importer.addPendingAnyway(pending.pending.value.first().id).getOrThrow()
            assertEquals(2, db.videoDao().getAllNow().size)
        } finally { db.close() }
    }

    @Test fun concurrentSavesWithSameNameNeverReplaceExistingBytes() = runBlocking {
        val files = List(8) { index ->
            async(Dispatchers.IO) { storage.save(byteArrayOf(index.toByte()).inputStream(), "same.mp4") }
        }.awaitAll()
        assertEquals(8, files.toSet().size)
        files.forEachIndexed { index, file -> assertArrayEquals(byteArrayOf(index.toByte()), file.readBytes()) }
    }

    @Test fun interruptedCopyNeverPublishesPartialFile() {
        val source = object : java.io.ByteArrayInputStream(ByteArray(20_000)) {
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (pos > 0) throw kotlinx.coroutines.CancellationException()
                return super.read(buffer, offset, length)
            }
        }
        assertThrows(kotlinx.coroutines.CancellationException::class.java) { storage.save(source, "copy.mp4") }
        assertTrue(File(root, "videos").listFiles()!!.isEmpty())
    }

    @Test fun compressionInvalidatesPendingHashWrite() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        try {
            val repo = VideoRepository(db.videoDao())
            val old = Video(0, "old", "/old", 250, null, 0, 4044)
            val id = repo.insert(old)
            val before = repo.getById(id)!!
            assertTrue(repo.replaceFile(id, before.filePath, "/new", 4000, 250))
            assertFalse(repo.setContentHash(before, "stale"))
            assertNull(repo.getById(id)!!.contentHash)
            assertTrue(repo.setContentHash(repo.getById(id)!!, "current"))
            assertEquals("current", repo.getById(id)!!.contentHash)
        } finally { db.close() }
    }

    @Test fun unavailablePickerFileReturnsFailureInsteadOfCrashing() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        try {
            val importer = VideoImporter(context, VideoRepository(db.videoDao()), ExternalDownloader(context, storage), storage, PendingDuplicates())
            val uri = android.net.Uri.fromFile(File(root, "missing.mp4"))
            assertTrue(importer.importUri(uri, fromPicker = true).isFailure)
            assertTrue(db.videoDao().getAllNow().isEmpty())
        } finally { db.close() }
    }

    @Test fun rejectionBeforeCopyClosesSource() {
        var closed = false
        val source = object : java.io.ByteArrayInputStream(byteArrayOf(1, 2)) {
            override fun close() { closed = true; super.close() }
        }
        assertThrows(IllegalArgumentException::class.java) {
            storage.save(source, "too-big.mp4", totalBytes = 2, maxBytes = 1)
        }
        assertTrue(closed)
    }

    @Test fun dspPreservesPcmIncludingNonZeroOffsetAndShortTail() {
        val dsp = DspAudioProcessor(AudioAnalyzer(), router)
        for (size in listOf(4096, 12, 0, 6100)) {
            val original = ByteArray(size + 6) { it.toByte() }
            val input = ByteBuffer.allocateDirect(original.size).put(original).apply { position(6) }
            dsp.queueInput(input)
            assertFalse(input.hasRemaining())
            val output = dsp.output
            val bytes = ByteArray(output.remaining()).also { output.get(it) }
            assertArrayEquals(original.copyOfRange(6, original.size), bytes)
        }
    }
}
