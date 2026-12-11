package com.example.vertex.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.example.vertex.domain.model.PhotoIssue
import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.domain.model.PhotoPrepareResult
import com.example.vertex.domain.photo.PhotoQuality
import com.example.vertex.domain.repository.PhotoProcessor
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext


class AndroidPhotoProcessor(
    private val context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PhotoProcessor {

    private val photosDir: File get() = File(context.filesDir, "avatar_photos").apply { mkdirs() }
    private val previewDir: File get() = File(context.cacheDir, "avatar_photo_previews").apply { mkdirs() }

    override suspend fun prepare(source: String, kind: PhotoKind): PhotoPrepareResult = withContext(dispatcher) {
        val uri = Uri.parse(source)
        try {
            process(uri, kind)
        } catch (e: IOException) {
            unsupported()
        } catch (e: SecurityException) {
            unsupported()
        } catch (e: OutOfMemoryError) {
            unsupported()
        } finally {
            PhotoFiles.deleteIfOwnCameraFile(context, uri)
        }
    }

    private fun process(uri: Uri, kind: PhotoKind): PhotoPrepareResult {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        val w = bounds.outWidth
        val h = bounds.outHeight
        val mime = bounds.outMimeType
        if (w <= 0 || h <= 0 || (mime != "image/jpeg" && mime != "image/png")) return unsupported()
        if (w.toLong() * h > MAX_PIXELS) return unsupported()

        var sample = 1
        while (maxOf(w, h) / (sample * 2) >= PhotoQuality.MAX_SIDE) sample *= 2
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, decodeOptions) }
            ?: return unsupported()

        val orientation = if (mime == "image/jpeg") {
            resolver.openInputStream(uri).use {
                if (it == null) ExifInterface.ORIENTATION_NORMAL
                else ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        } else ExifInterface.ORIENTATION_NORMAL
        val oriented = applyOrientation(decoded, orientation)
        val (storedW, storedH) = PhotoQuality.storedSize(oriented.width, oriented.height)
        val stored = if (storedW == oriented.width && storedH == oriented.height) oriented
        else Bitmap.createScaledBitmap(oriented, storedW, storedH, true).also { if (it !== oriented) oriented.recycle() }

        val (probeW, probeH) = PhotoQuality.probeSize(stored.width, stored.height)
        val probe = if (probeW == stored.width && probeH == stored.height) stored
        else Bitmap.createScaledBitmap(stored, probeW, probeH, true)
        val pixels = IntArray(probeW * probeH)
        probe.getPixels(pixels, 0, probeW, 0, 0, probeW, probeH)
        val gray = IntArray(pixels.size) { i ->
            val p = pixels[i]
            PhotoQuality.luma((p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF)
        }
        if (probe !== stored) probe.recycle()

        val issues = PhotoQuality.assess(stored.width, stored.height, gray, probeW, probeH)
        return try {
            if (issues.isEmpty()) {
                val file = File(photosDir, "${kind.apiValue}_${System.currentTimeMillis()}.jpg")
                file.outputStream().use { stored.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
                PhotoPrepareResult.Accepted(file.absolutePath, stored.width, stored.height)
            } else {
                PhotoPrepareResult.Rejected(issues, previewPath = writePreview(stored, kind))
            }
        } finally {
            stored.recycle()
        }
    }

    private fun writePreview(bitmap: Bitmap, kind: PhotoKind): String? = try {
        val scale = minOf(1f, PREVIEW_SIDE.toFloat() / maxOf(bitmap.width, bitmap.height))
        val preview = Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true)
        val file = File(previewDir, "${kind.apiValue}_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { preview.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        if (preview !== bitmap) preview.recycle()
        file.absolutePath
    } catch (e: Exception) {
        null
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun unsupported() = PhotoPrepareResult.Rejected(setOf(PhotoIssue.UNSUPPORTED), previewPath = null)

    override fun exists(path: String): Boolean = File(path).isFile

    override fun delete(path: String) {
        File(path).delete()
    }

    private companion object {
        const val MAX_PIXELS = 40_000_000L
        const val JPEG_QUALITY = 90
        const val PREVIEW_SIDE = 480
    }
}
