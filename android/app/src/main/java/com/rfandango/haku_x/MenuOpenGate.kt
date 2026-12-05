package com.rfandango.haku_x

/**
 * Main-thread gate for menu entry points that can arrive through more than one
 * Android input path (legacy Back KeyEvent, Android 13+ back callback, Guide).
 */
internal class MenuOpenGate(private val debounceMs: Long = DEFAULT_DEBOUNCE_MS) {
  private var lastAcceptedAtMs = Long.MIN_VALUE

  fun tryOpen(nowMs: Long, dialogAlreadyShowing: Boolean): Boolean {
    if (dialogAlreadyShowing) return false
    if (lastAcceptedAtMs != Long.MIN_VALUE &&
      nowMs >= lastAcceptedAtMs && nowMs - lastAcceptedAtMs < debounceMs
    ) {
      return false
    }
    lastAcceptedAtMs = nowMs
    return true
  }

  companion object {
    const val DEFAULT_DEBOUNCE_MS = 500L
  }
}
