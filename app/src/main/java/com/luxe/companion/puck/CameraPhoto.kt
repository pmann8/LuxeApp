package com.luxe.companion.puck

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import kotlin.math.max

/**
 * The puck photo taken with this phone's own camera app, for people who run Luxe on the phone in their hand:
 * scanning a QR on your own screen breaks the flow. The camera writes a full-size JPEG to the cache; [shrink]
 * turns it upright and down to the 1600 px the companion page uploads, so Gemini gets the same photo either way.
 */
object CameraPhoto {
    const val MAX_PX = 1600
    private const val DIR = "puckcam"

    /** A fresh file in the cache and the content Uri the camera app writes to. */
    fun target(ctx: Context): Pair<File, Uri> {
        val dir = File(ctx.cacheDir, DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // only the last one is ever needed
        val f = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        return f to FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    }

    /** The photo upright, long edge ≤ [MAX_PX], as a JPEG in [outDir]; null when the camera wrote nothing. */
    fun shrink(raw: File, outDir: File, stage: String): File? {
        outDir.mkdirs()
        val f = resize(raw, File(outDir, "puck_${System.currentTimeMillis()}_$stage.jpg"), MAX_PX) ?: return null
        raw.delete()
        return f
    }

    /** [raw] upright with its long edge ≤ [maxPx], written to [out] as a JPEG ([raw] is kept); null when it is no image. */
    fun resize(raw: File, out: File, maxPx: Int, quality: Int = 88): File? {
        if (!raw.exists() || raw.length() == 0L) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(raw.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
        val decoded = BitmapFactory.decodeFile(raw.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val degrees = runCatching {
            when (ExifInterface(raw.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        val scale = minOf(1f, maxPx.toFloat() / max(decoded.width, decoded.height))
        val m = Matrix().apply { postScale(scale, scale); postRotate(degrees) }
        val bmp = if (scale < 1f || degrees != 0f) Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true) else decoded
        out.parentFile?.mkdirs()
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        if (bmp !== decoded) bmp.recycle()
        decoded.recycle()
        return out
    }
}
