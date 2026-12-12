package ru.spgsroot.peachy.translate

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.assertTrue

/** Keep explicit evaluation inputs mandatory. A clean install needs no external page corpus. */
internal fun detectorPage(context: Context): ByteArray {
    val requested = InstrumentationRegistry.getArguments().getString("page")
    val page = File(context.getExternalFilesDir("eval"), "pages/${requested ?: "1.webp"}")
    if (requested == null && !page.exists()) return syntheticPage(text = true)
    assertTrue("Push fixture $page", page.isFile)
    return page.readBytes()
}

internal fun syntheticPage(height: Int = 1200, text: Boolean = false, japanese: Boolean = false): ByteArray {
    val bitmap = Bitmap.createBitmap(800, height, Bitmap.Config.ARGB_8888)
    try {
        bitmap.eraseColor(Color.WHITE)
        if (text) {
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 100f; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
            val ys = if (height > 1200) listOf(300, 1500, 2900, 4300, 5700) else listOf(400)
            for (y in ys) {
                canvas.drawText(if (japanese) "こんにちは" else "HELLO", 100f, y.toFloat(), paint)
                canvas.drawText(if (japanese) "世界です" else "WORLD", 100f, y + 110f, paint)
            }
        }
        return ByteArrayOutputStream().also { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }.toByteArray()
    } finally { bitmap.recycle() }
}
