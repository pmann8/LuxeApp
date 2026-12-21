package com.luxe.companion.puck

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.nio.file.Files

/** A full-size camera photo comes out upright and at the companion page's 1600 px, like an uploaded one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CameraPhotoTest {
    private val dir: File = Files.createTempDirectory("cam").toFile()

    private fun jpeg(w: Int, h: Int, orientation: Int): File {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.DKGRAY) }
        val f = File(dir, "raw_${w}x$h.jpg")
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        ExifInterface(f.path).apply { setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString()); saveAttributes() }
        return f
    }

    @Test fun shrinksAndTurnsUpright() {
        val raw = jpeg(4000, 3000, ExifInterface.ORIENTATION_ROTATE_90)
        val out = CameraPhoto.shrink(raw, File(dir, "pucks"), "after")!!
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(out.path, o)
        assertEquals(1200, o.outWidth) // portrait after the turn
        assertEquals(1600, o.outHeight)
        assert(out.name.endsWith("_after.jpg"))
        assertFalse(raw.exists())
    }

    @Test fun smallPhotoKeepsItsSize() {
        val out = CameraPhoto.shrink(jpeg(800, 600, ExifInterface.ORIENTATION_NORMAL), File(dir, "pucks"), "before")!!
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(out.path, o)
        assertEquals(800, o.outWidth)
    }

    @Test fun cancelledCameraWritesNothing() {
        assertNull(CameraPhoto.shrink(File(dir, "missing.jpg"), File(dir, "pucks"), "before"))
        val empty = File(dir, "empty.jpg").apply { writeBytes(ByteArray(0)) }
        assertNull(CameraPhoto.shrink(empty, File(dir, "pucks"), "before"))
    }
}
