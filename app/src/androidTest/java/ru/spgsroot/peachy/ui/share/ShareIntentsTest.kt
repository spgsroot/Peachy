package ru.spgsroot.peachy.ui.share

import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import ru.spgsroot.peachy.MainActivity

@RunWith(AndroidJUnit4::class)
class ShareIntentsTest {
    private val photo = Uri.parse("content://photos/1")
    private val video = Uri.parse("content://videos/2")

    @Test fun singleSendIsForwardedWithAnExplicitReadGrantAndClipData() {
        val source = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, photo)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val forwarded = ShareIntents.forward(InstrumentationRegistry.getInstrumentation().targetContext, source)!!
        assertEquals(listOf(photo), ShareIntents.streams(forwarded))
        assertEquals("image/jpeg", forwarded.type)
        assertEquals(photo, forwarded.clipData!!.getItemAt(0).uri)
        assertTrue(forwarded.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test fun multipleAndClipOnlyStreamsArePreservedOnceAndInOrder() {
        val source = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(photo, video))
            clipData = ClipData.newRawUri("photo", photo).apply { addItem(ClipData.Item(video)) }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        val forwarded = ShareIntents.forward(InstrumentationRegistry.getInstrumentation().targetContext, source)!!
        assertEquals(listOf(photo, video), ShareIntents.streams(forwarded))
        assertEquals(2, forwarded.clipData!!.itemCount)
        assertEquals(video, forwarded.clipData!!.getItemAt(1).uri)
        assertTrue(forwarded.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION != 0)
        val clipOnly = Intent(Intent.ACTION_SEND_MULTIPLE).apply { clipData = source.clipData }
        assertEquals(listOf(photo, video), ShareIntents.streams(clipOnly))
    }

    @Test fun clipUrisMissingFromExtrasStillReceiveForwardedReadGrants() {
        val source = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(photo))
            clipData = ClipData.newRawUri("video", video)
        }
        val forwarded = ShareIntents.forward(InstrumentationRegistry.getInstrumentation().targetContext, source)!!
        assertEquals(listOf(photo, video), ShareIntents.streams(forwarded))
        val granted = (0 until forwarded.clipData!!.itemCount).map { forwarded.clipData!!.getItemAt(it).uri }.toSet()
        assertEquals(setOf(photo, video), granted)
    }

    @Test fun onlyContentStreamsFromSupportedActionsAreAccepted() {
        val source = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(Uri.parse("file:///private"), photo))
        }
        assertEquals(listOf(photo), ShareIntents.streams(source))
        source.action = Intent.ACTION_EDIT
        assertTrue(ShareIntents.streams(source).isEmpty())
        assertNull(ShareIntents.forward(InstrumentationRegistry.getInstrumentation().targetContext, source))
    }

    @Test fun externalDownloaderQueriesMatchVideoUrlsWithoutMatchingGenericWebLinks() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pm = context.packageManager
        val videoUri = Uri.parse("https://example.com/15950729486800.webm")

        @Suppress("DEPRECATION")
        fun resolvesShareReceiver(intent: Intent): Boolean {
            val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            return matches.any {
                it.activityInfo.packageName == context.packageName &&
                    it.activityInfo.name == ShareReceiverActivity::class.java.name
            }
        }

        for (mime in listOf("video/webm", "application/octet-stream", "*/*")) {
            val browsableTyped = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(videoUri, mime)
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            assertTrue("Expected ShareReceiverActivity to match BROWSABLE $mime", resolvesShareReceiver(browsableTyped))
        }

        val browsableUntypedVideo = Intent(Intent.ACTION_VIEW, videoUri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        assertTrue("Expected ShareReceiverActivity to match BROWSABLE .webm URL", resolvesShareReceiver(browsableUntypedVideo))

        val nonBrowsableTyped = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(videoUri, "video/webm")
        }
        assertTrue("Expected ShareReceiverActivity to match non-BROWSABLE video/webm", resolvesShareReceiver(nonBrowsableTyped))

        for (browsable in listOf(true, false)) {
            val genericWebIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/")).apply {
                if (browsable) addCategory(Intent.CATEGORY_BROWSABLE)
            }
            assertFalse(
                "ShareReceiverActivity must not match bare https://example.com/ (browsable=$browsable)",
                resolvesShareReceiver(genericWebIntent)
            )
        }

        val incoming = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(videoUri, "video/webm")
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val forwarded = ShareIntents.forward(context, incoming)!!
        assertEquals(MainActivity::class.java.name, forwarded.component?.className)
        assertEquals(Intent.ACTION_SEND, forwarded.action)
        assertEquals("text/plain", forwarded.type)
        assertEquals(videoUri.toString(), forwarded.getStringExtra(Intent.EXTRA_TEXT))
    }
}
