package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.QrCodeCodec
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun QrCodePreviewBox(
  payload: String,
  modifier: Modifier = Modifier,
  size: Dp = 200.dp,
) {
  var isLoading by remember(payload) { mutableStateOf(true) }
  val bitmap by
    produceState<ImageBitmap?>(initialValue = null, payload) {
      isLoading = true
      value = withContext(Dispatchers.Default) { QrCodeCodec.encodeToBitmap(payload, 512)?.asImageBitmap() }
      isLoading = false
    }
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color.White,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.size(size),
  ) {
    val current = bitmap
    when {
      current != null -> {
        Image(
          bitmap = current,
          contentDescription = "QR code image",
          modifier = Modifier.fillMaxSize().padding(12.dp),
        )
      }
      isLoading -> {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
        }
      }
      else -> {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Text("QR unavailable", style = MaterialTheme.typography.bodySmall, color = Color.Black)
        }
      }
    }
  }
}

@Composable
fun QrScannerDialog(
  title: String = "Scan QR Code",
  subtitle: String = "Point your camera at a partner QR key or trigger QR, or pick a saved QR image.",
  onDismiss: () -> Unit,
  onScanned: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var scanError by remember { mutableStateOf<String?>(null) }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
      if (!granted) {
        scanError = "Camera permission declined. You can still pick a QR image from Photos."
      }
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        scope.launch {
          val decoded = withContext(Dispatchers.IO) { QrCodeCodec.decodeFromUri(context, uri) }
          if (!decoded.isNullOrBlank()) {
            onScanned(decoded)
          } else {
            scanError = "No readable QR code found in the selected image."
          }
        }
      }
    }

  LaunchedEffect(Unit) {
    if (!hasCameraPermission) {
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.QrCodeScanner,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        if (hasCameraPermission) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center,
          ) {
            CameraQrAnalyzerView(
              onDecoded = onScanned,
              onCameraError = { scanError = it },
            )
          }
        } else {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.CameraAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
              )
              Text(
                text = "Camera permission is needed for live QR scanning.",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
              )
              Button(onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Grant Camera")
              }
            }
          }
        }

        if (scanError != null) {
          Text(
            text = scanError.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
          )
        }

        OutlinedButton(
          onClick = {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("qr_pick_image_button"),
        ) {
          Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(8.dp))
          Text("Pick QR Image")
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@Composable
private fun CameraQrAnalyzerView(
  onDecoded: (String) -> Unit,
  onCameraError: (String) -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val delivered = remember { AtomicBoolean(false) }
  val executor = remember { Executors.newSingleThreadExecutor() }

  DisposableEffect(Unit) {
    onDispose { executor.shutdown() }
  }

  AndroidView(
    factory = { ctx ->
      PreviewView(ctx).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
      }
    },
    update = { previewView ->
      val future = ProcessCameraProvider.getInstance(context)
      future.addListener(
        {
          runCatching {
            val provider = future.get()
            val preview =
              Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
              }
            val analysis =
              ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { imageAnalysis ->
                  val reader = MultiFormatReader()
                  imageAnalysis.setAnalyzer(executor) { proxy ->
                    try {
                      if (!delivered.get()) {
                        val decoded = decodeYPlaneQr(reader, proxy)
                        if (!decoded.isNullOrBlank() && delivered.compareAndSet(false, true)) {
                          previewView.post { onDecoded(decoded) }
                        }
                      }
                    } finally {
                      proxy.close()
                    }
                  }
                }
            provider.unbindAll()
            provider.bindToLifecycle(
              lifecycleOwner,
              CameraSelector.DEFAULT_BACK_CAMERA,
              preview,
              analysis,
            )
          }.onFailure { err ->
            onCameraError("Unable to open camera (${err.message ?: "Error"}). Try Pick QR Image.")
          }
        },
        ContextCompat.getMainExecutor(context),
      )
    },
    modifier = Modifier.fillMaxSize(),
  )
}

private fun decodeYPlaneQr(reader: MultiFormatReader, image: ImageProxy): String? =
  runCatching {
    val plane = image.planes.firstOrNull() ?: return@runCatching null
    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val width = image.width
    val height = image.height
    val yData = ByteArray(width * height)
    if (rowStride == width) {
      buffer.get(yData, 0, yData.size)
    } else {
      val rowBuffer = ByteArray(rowStride)
      for (row in 0 until height) {
        buffer.position(row * rowStride)
        val len = minOf(rowStride, buffer.remaining())
        buffer.get(rowBuffer, 0, len)
        System.arraycopy(rowBuffer, 0, yData, row * width, width)
      }
    }
    val source =
      PlanarYUVLuminanceSource(
        yData,
        width,
        height,
        0,
        0,
        width,
        height,
        false,
      )
    reader.decode(BinaryBitmap(HybridBinarizer(source))).text
  }.getOrNull()
