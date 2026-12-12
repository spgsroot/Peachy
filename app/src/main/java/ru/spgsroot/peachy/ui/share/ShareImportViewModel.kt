package ru.spgsroot.peachy.ui.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.spgsroot.peachy.data.storage.PhotoImporter
import ru.spgsroot.peachy.data.storage.LinkDownloader
import ru.spgsroot.peachy.data.storage.VideoImporter

/** Activity-scoped: shares are handled after authentication, regardless of the visible destination. */
@HiltViewModel
class ShareImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val savedState: SavedStateHandle,
    private val photoImporter: PhotoImporter,
    private val videoImporter: VideoImporter,
    private val linkDownloader: LinkDownloader
) : ViewModel() {
    private val queue = ShareImportQueue(
        initial = savedState.get<ArrayList<String>>("shareUris").orEmpty().mapIndexed { index, uri ->
            SharedStream(uri, savedState.get<ArrayList<String>>("shareTypes")?.getOrNull(index)?.ifEmpty { null })
        },
        initialRejected = savedState.get<Int>("shareRejected") ?: 0
    ) { streams, rejected ->
        savedState["shareUris"] = ArrayList(streams.map { it.uri })
        savedState["shareTypes"] = ArrayList(streams.map { it.type.orEmpty() })
        savedState["shareRejected"] = rejected
    }
    val hasPending = queue.hasPending
    val results = queue.results
    val linkResults = linkDownloader.results

    fun enqueue(intent: Intent?) {
        val streams = ShareIntents.streams(intent).map { SharedStream(it.toString(), intent?.type) }
        val links = ShareIntents.links(intent).map { SharedStream(it, null) }
        queue.enqueue(streams + links, ShareIntents.rejected(intent))
    }

    /** The caller must remain authenticated; cancelling this call keeps the unprocessed queue. */
    suspend fun importPending() = queue.drain { stream ->
        // A link is handed to the app-scoped downloader and leaves the queue at once, so locking
        // the app or leaving it neither cancels the download nor repeats it on the next unlock.
        if (ShareUriPolicy.isLink(stream.uri)) {
            linkDownloader.start(stream.uri)
            return@drain SharedMediaKind.LINK
        }
        val uri = Uri.parse(stream.uri)
        val kind = withContext(Dispatchers.IO) {
            val providerType = try { context.contentResolver.getType(uri) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { null }
            ShareUriPolicy.mediaKind(providerType, stream.type)
        }
        dispatchSharedImport(
            kind,
            { photoImporter.importUri(uri).getOrThrow() },
            { videoImporter.importUri(uri).getOrThrow() }
        )
    }
}
