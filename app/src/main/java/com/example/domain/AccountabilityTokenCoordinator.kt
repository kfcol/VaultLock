package com.example.domain

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Coordinates live NFC tag scans dispatched from MainActivity foreground dispatch
 * to open dialogs (Accountability Password / Partner Gate / NFC Binding / Context Triggers).
 */
object AccountabilityTokenCoordinator {

  private val _scannedNfcUid = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val scannedNfcUid: SharedFlow<String> = _scannedNfcUid.asSharedFlow()

  private val captureListeners = AtomicInteger(0)

  fun registerCaptureConsumer() {
    captureListeners.incrementAndGet()
  }

  fun unregisterCaptureConsumer() {
    while (true) {
      val current = captureListeners.get()
      if (current <= 0) break
      if (captureListeners.compareAndSet(current, current - 1)) break
    }
  }

  val hasActiveCaptureConsumer: Boolean
    get() = captureListeners.get() > 0

  fun emitNfcTagUid(uidHex: String) {
    val clean = uidHex.trim().uppercase()
    if (clean.isNotBlank()) {
      _scannedNfcUid.tryEmit(clean)
    }
  }

  fun bytesToHex(bytes: ByteArray): String =
    bytes.joinToString("") { "%02X".format(it) }
}
