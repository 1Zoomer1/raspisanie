package com.example.raspisanie

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object Blur {
    private const val W = 480
    private const val H = 240
    private const val R = 44f

    private fun file(c: Context) = File(c.filesDir, "bg.png")

    fun bitmap(c: Context): Bitmap? {
        val f = file(c)
        return if (f.exists()) BitmapFactory.decodeFile(f.path) else null
    }

    fun fromUri(c: Context, uri: Uri): Boolean {
        try {
            val bounds = BitmapFactory.Options()
            bounds.inJustDecodeBounds = true
            c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 1400) sample *= 2
            val opts = BitmapFactory.Options()
            opts.inSampleSize = sample
            val src = c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return false
            val out = make(src)
            FileOutputStream(file(c)).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return true
        } catch (e: Exception) {
            return false
        }
    }

    private fun make(src: Bitmap): Bitmap {
        val s = maxOf(W / src.width.toFloat(), H / src.height.toFloat())
        val sw = maxOf(W, (src.width * s).toInt())
        val sh = maxOf(H, (src.height * s).toInt())
        val scaled = Bitmap.createScaledBitmap(src, sw, sh, true)
        var cur = Bitmap.createBitmap(scaled, (sw - W) / 2, (sh - H) / 2, W, H)

        // Размытие: несколько раз уменьшаем картинку вдвое, затем растягиваем обратно.
        var w = W
        var h = H
        while (w > 30) {
            w /= 2
            h /= 2
            cur = Bitmap.createScaledBitmap(cur, w, h, true)
        }
        while (w < W) {
            w *= 2
            h *= 2
            cur = Bitmap.createScaledBitmap(cur, w, h, true)
        }

        val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val rect = RectF(0f, 0f, W.toFloat(), H.toFloat())

        val photo = Paint(Paint.ANTI_ALIAS_FLAG)
        photo.shader = BitmapShader(cur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        cv.drawRoundRect(rect, R, R, photo)

        val tint = Paint(Paint.ANTI_ALIAS_FLAG)
        tint.color = 0x66101820
        cv.drawRoundRect(rect, R, R, tint)

        val line = Paint(Paint.ANTI_ALIAS_FLAG)
        line.style = Paint.Style.STROKE
        line.strokeWidth = 2f
        line.color = 0x55FFFFFF
        cv.drawRoundRect(RectF(1f, 1f, W - 1f, H - 1f), R, R, line)
        return out
    }
}
