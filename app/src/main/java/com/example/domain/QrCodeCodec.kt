package com.example.domain

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.security.SecureRandom
import java.util.Locale

object QrCodeCodec {

  private const val TOKEN_PREFIX = "allagi://key/"

  fun generateTriggerKey(prefix: String = "focus"): String {
    val cleanPrefix =
      prefix
        .trim()
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9_-]"), "-")
        .trim('-')
        .ifBlank { "focus" }
        .take(24)
    val bytes = ByteArray(12)
    SecureRandom().nextBytes(bytes)
    val hex = bytes.joinToString("") { "%02x".format(it) }
    return "$TOKEN_PREFIX$cleanPrefix-$hex"
  }

  fun encodeToBitmap(payload: String, size: Int = 512): Bitmap? {
    val clean = payload.trim()
    if (clean.isEmpty() || size <= 0) return null
    return runCatching {
      val hints =
        mapOf(
          EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
          EncodeHintType.MARGIN to 2,
          EncodeHintType.CHARACTER_SET to "UTF-8",
        )
      val matrix = QRCodeWriter().encode(clean, BarcodeFormat.QR_CODE, size, size, hints)
      val width = matrix.width
      val height = matrix.height
      val pixels = IntArray(width * height)
      for (y in 0 until height) {
        val offset = y * width
        for (x in 0 until width) {
          pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
        }
      }
      Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }.getOrNull()
  }

  fun decodeFromUri(context: Context, uri: Uri): String? =
    runCatching {
      val rawBitmap =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream)
        } ?: return@runCatching null
      val scaled =
        if (rawBitmap.width > 1024 || rawBitmap.height > 1024) {
          val ratio = minOf(1024f / rawBitmap.width, 1024f / rawBitmap.height)
          Bitmap.createScaledBitmap(
            rawBitmap,
            (rawBitmap.width * ratio).toInt().coerceAtLeast(1),
            (rawBitmap.height * ratio).toInt().coerceAtLeast(1),
            true,
          )
        } else {
          rawBitmap
        }
      val w = scaled.width
      val h = scaled.height
      val pixels = IntArray(w * h)
      scaled.getPixels(pixels, 0, w, 0, 0, w, h)
      val source = RGBLuminanceSource(w, h, pixels)
      MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source))).text?.trim()
    }.getOrNull()

  fun shareQrBitmap(context: Context, payload: String, title: String) {
    val bitmap = encodeToBitmap(payload, 512) ?: return
    val savedUri =
      runCatching {
        val resolver = context.contentResolver
        val fileName = "allagi_qr_${System.currentTimeMillis()}.png"
        val values =
          ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/Allagi",
              )
              put(MediaStore.Images.Media.IS_PENDING, 1)
            }
          }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
          resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
          }
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
          }
        }
        uri
      }.getOrNull()

    val shareIntent =
      if (savedUri != null) {
        Intent(Intent.ACTION_SEND).apply {
          type = "image/png"
          putExtra(Intent.EXTRA_STREAM, savedUri)
          putExtra(Intent.EXTRA_TEXT, payload)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      } else {
        Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, payload)
        }
      }
    runCatching {
      context.startActivity(
        Intent.createChooser(shareIntent, title).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
    }
  }
}
