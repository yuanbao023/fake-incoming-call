package com.example.customizedincomingcall.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

/**
 * 把相册/通讯录选出来的 content:// 图片复制到 App 私有目录并压缩，
 * 避免授权失效或原图被删后头像变空白。保存的是文件绝对路径。
 */
object ImageStore {
    private const val DIR = "avatars"
    private const val MAX_SIZE = 512

    fun persist(context: Context, source: Uri): String? = try {
        val dir = File(context.filesDir, DIR).apply { if (!exists()) mkdirs() }
        val bytes = context.contentResolver.openInputStream(source)?.use { it.readBytes() }
            ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val scale = maxOf(1, roundDownPow2(maxOf(bounds.outWidth, bounds.outHeight) / MAX_SIZE))
        val decode = BitmapFactory.Options().apply { inSampleSize = scale }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decode) ?: return null
        val out = File(dir, "av_${System.currentTimeMillis()}_${(0..9999).random()}.jpg")
        out.outputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
        }
        bitmap.recycle()
        out.absolutePath
    } catch (_: Exception) {
        null
    }

    private fun roundDownPow2(value: Int): Int {
        var v = 1
        while (v * 2 <= value) v *= 2
        return v
    }
}
