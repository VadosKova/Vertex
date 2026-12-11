package com.example.vertex.data.photo

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object PhotoFiles {
    private const val CAMERA_DIR = "camera"

    fun authority(context: Context) = "${context.packageName}.fileprovider"

    fun newCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, CAMERA_DIR).apply { mkdirs() }
        val file = File.createTempFile("capture_", ".jpg", dir)
        return FileProvider.getUriForFile(context, authority(context), file)
    }

    fun deleteIfOwnCameraFile(context: Context, uri: Uri) {
        if (uri.authority != authority(context)) return
        try {
            context.contentResolver.delete(uri, null, null)
        } catch (e: Exception) {
            // кеш однаково очищується системою
        }
    }
}
