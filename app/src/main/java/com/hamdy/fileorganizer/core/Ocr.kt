package com.hamdy.fileorganizer.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

/**
 * Arabic OCR — the FALLBACK reading path of v2, used only when a file has no
 * usable text layer (spec order: text first, pixels last).
 *
 * Tesseract 5 via Tesseract4Android with the bundled tessdata_fast
 * `ara.traineddata` — fully on-device, no network. PDF pages are rendered
 * with the framework's own [PdfRenderer] (no extra dependency).
 */
object Ocr {

    private const val LANG = "ara"
    private const val MAX_DIMENSION = 2600
    private const val MAX_PDF_PAGES = 3

    @Volatile private var dataReady = false
    private val lock = Any()

    /** OCR a standalone image file (jpg/png/…). Returns "" on any failure. */
    fun recognizeImage(context: Context, uri: Uri): String {
        val bitmap = decodeDownsampled(context, uri) ?: return ""
        return try {
            recognizeBitmap(context, bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * OCR the first [MAX_PDF_PAGES] pages of a PDF by rendering them to
     * bitmaps. Used only for image-only PDFs (no text layer).
     */
    fun recognizePdfPages(context: Context, uri: Uri): String {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        return try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return ""
            renderer = PdfRenderer(pfd)
            val out = StringBuilder()
            val pages = minOf(renderer.pageCount, MAX_PDF_PAGES)
            for (i in 0 until pages) {
                val page = renderer.openPage(i)
                try {
                    // ~200 dpi at A4 width: sharp enough for Tesseract, still light.
                    val scale = 1700f / page.width
                    val w = (page.width * scale).toInt().coerceAtLeast(1)
                    val h = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    try {
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val pageText = recognizeBitmap(context, bitmap)
                        if (pageText.isNotBlank()) out.append(pageText).append('\n')
                    } finally {
                        bitmap.recycle()
                    }
                } finally {
                    page.close()
                }
                if (TextNorm.letterCount(out.toString()) >= 600) break // enough evidence
            }
            out.toString()
        } catch (e: Exception) {
            ""
        } finally {
            try { renderer?.close() } catch (ignored: Exception) { }
            try { pfd?.close() } catch (ignored: Exception) { }
        }
    }

    /** OCR one bitmap. The caller keeps ownership of the bitmap. */
    fun recognizeBitmap(context: Context, bitmap: Bitmap): String {
        return try {
            synchronized(lock) {
                ensureTessdata(context)
                val tess = TessBaseAPI()
                try {
                    if (!tess.init(context.filesDir.absolutePath, LANG)) return ""
                    tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
                    tess.setImage(bitmap)
                    tess.utF8Text ?: ""
                } finally {
                    try { tess.recycle() } catch (ignored: Exception) { }
                }
            }
        } catch (e: Exception) {
            ""
        }
    }

    private fun ensureTessdata(context: Context) {
        if (dataReady) return
        val dir = File(context.filesDir, "tessdata").apply { mkdirs() }
        val target = File(dir, "$LANG.traineddata")
        if (!target.exists() || target.length() == 0L) {
            context.assets.open("tessdata/$LANG.traineddata").use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
        dataReady = true
    }

    private fun decodeDownsampled(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > MAX_DIMENSION || bounds.outHeight / sample > MAX_DIMENSION) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }
}
