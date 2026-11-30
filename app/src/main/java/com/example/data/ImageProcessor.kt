package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ProcessedNohaImage(
  val fullBase64: String,
  val thumbnailBase64: String,
  val mimeType: String,
  val width: Int,
  val height: Int,
  val compressedSizeBytes: Int,
  val originalSizeBytes: Int,
)

object NohaBitmapCache {
  private val cache =
    object : LruCache<String, ImageBitmap>(24) {}

  suspend fun decodeBase64(keyHint: String, base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    val key = "$keyHint:${shaKey(base64)}"
    cache.get(key)?.let { return it }
    return withContext(Dispatchers.Default) {
      try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
        val imageBitmap = bmp.asImageBitmap()
        cache.put(key, imageBitmap)
        imageBitmap
      } catch (_: Exception) {
        null
      }
    }
  }

  private fun shaKey(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.take(256).toByteArray())
    return digest.take(6).joinToString("") { "%02x".format(it) } + ":${input.length}"
  }
}

object ImageProcessor {
  private const val MAX_FIRESTORE_BINARY_BYTES = 660_000
  private const val MAX_THUMBNAIL_BINARY_BYTES = 52_000

  fun createTempCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File.createTempFile("noha_capture_", ".jpg", dir)
    return FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      file,
    )
  }

  suspend fun processNohaImage(
    context: Context,
    uri: Uri,
    optimizeForMobile: Boolean,
  ): ProcessedNohaImage =
    withContext(Dispatchers.IO) {
      val resolver = context.contentResolver
      val originalSize =
        resolver.openAssetFileDescriptor(uri, "r")?.use { it.length.toInt().coerceAtLeast(0) } ?: 0

      // 1. Read image bounds
      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOptions)
      }
      require(boundsOptions.outWidth > 0 && boundsOptions.outHeight > 0) {
        "Unable to decode the selected image."
      }

      // 2. Read EXIF orientation
      val orientation =
        resolver.openInputStream(uri)?.use { stream ->
          try {
            ExifInterface(stream).getAttributeInt(
              ExifInterface.TAG_ORIENTATION,
              ExifInterface.ORIENTATION_NORMAL,
            )
          } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
          }
        } ?: ExifInterface.ORIENTATION_NORMAL

      val targetMaxEdge = if (optimizeForMobile) 1560 else 2048
      val sampleSize = calculateInSampleSize(boundsOptions.outWidth, boundsOptions.outHeight, targetMaxEdge)

      val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val decoded =
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: error("Could not read selected image file.")

      val oriented = applyExifOrientation(decoded, orientation)
      if (oriented !== decoded) {
        decoded.recycle()
      }

      // 3. Scale cleanly to targetMaxEdge while preserving crisp handwritten ink legibility
      val fullBitmap = scaleDownIfNeeded(oriented, targetMaxEdge)
      if (fullBitmap !== oriented) {
        oriented.recycle()
      }

      // 4. Compress JPEG within Firestore 1 MiB safety budget
      var quality = if (optimizeForMobile) 82 else 88
      var fullBytes = compressJpeg(fullBitmap, quality)
      while (fullBytes.size > MAX_FIRESTORE_BINARY_BYTES && quality > 48) {
        quality -= 8
        fullBytes = compressJpeg(fullBitmap, quality)
      }

      var workingBitmap = fullBitmap
      while (fullBytes.size > MAX_FIRESTORE_BINARY_BYTES && max(workingBitmap.width, workingBitmap.height) > 960) {
        val nextMax = (max(workingBitmap.width, workingBitmap.height) * 0.8f).roundToInt()
        val smaller = scaleDownIfNeeded(workingBitmap, nextMax)
        if (workingBitmap !== fullBitmap) workingBitmap.recycle()
        workingBitmap = smaller
        fullBytes = compressJpeg(workingBitmap, quality)
      }

      val finalWidth = workingBitmap.width
      val finalHeight = workingBitmap.height

      // 5. Generate compact feed thumbnail (max 340px)
      val thumbBitmap = scaleDownIfNeeded(workingBitmap, 340)
      var thumbQuality = 72
      var thumbBytes = compressJpeg(thumbBitmap, thumbQuality)
      while (thumbBytes.size > MAX_THUMBNAIL_BINARY_BYTES && thumbQuality > 40) {
        thumbQuality -= 10
        thumbBytes = compressJpeg(thumbBitmap, thumbQuality)
      }

      if (thumbBitmap !== workingBitmap) thumbBitmap.recycle()
      if (workingBitmap !== fullBitmap) workingBitmap.recycle()
      fullBitmap.recycle()

      val fullBase64 = Base64.encodeToString(fullBytes, Base64.NO_WRAP)
      val thumbBase64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP)

      ProcessedNohaImage(
        fullBase64 = fullBase64,
        thumbnailBase64 = thumbBase64,
        mimeType = "image/jpeg",
        width = finalWidth,
        height = finalHeight,
        compressedSizeBytes = fullBytes.size,
        originalSizeBytes = if (originalSize > 0) originalSize else fullBytes.size,
      )
    }

  private fun calculateInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
    var inSampleSize = 1
    val longest = max(width, height)
    while (longest / (inSampleSize * 2) >= maxEdge) {
      inSampleSize *= 2
    }
    return inSampleSize
  }

  private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
    val longest = max(bitmap.width, bitmap.height)
    if (longest <= maxEdge) return bitmap
    val ratio = maxEdge.toFloat() / longest.toFloat()
    val newW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
    val newH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
  }

  private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
      else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
  }

  private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
    return out.toByteArray()
  }

  fun formatBytes(bytes: Int): String {
    if (bytes <= 0) return "—"
    return when {
      bytes < 1024 -> "$bytes B"
      bytes < 1024 * 1024 -> "${bytes / 1024} KB"
      else -> String.format("%.1f MB", bytes / (1024f * 1024f))
    }
  }
}
