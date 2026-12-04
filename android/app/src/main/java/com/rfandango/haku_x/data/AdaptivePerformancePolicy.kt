package com.rfandango.haku_x.data

/** Pure policy helpers for adaptive display pacing and thermal render quality. */
internal object AdaptivePerformancePolicy {
  const val MIN_SURFACE_RATE_HZ = 24
  const val MAX_SURFACE_RATE_HZ = 240
  const val FALLBACK_SURFACE_RATE_HZ = 60

  /**
   * Return a SurfaceFlinger content-rate hint. Zero clears the hint; invalid
   * native values fall back to the standard Xbox 60 Hz video mode.
   */
  fun surfaceRateHint(enabled: Boolean, xboxModeRateHz: Int): Int {
    if (!enabled) return 0
    return xboxModeRateHz.takeIf { it in MIN_SURFACE_RATE_HZ..MAX_SURFACE_RATE_HZ }
      ?: FALLBACK_SURFACE_RATE_HZ
  }

  /**
   * Keep the presentation filter fixed for any half-scale session, even when
   * 0.5x was selected per-game rather than through the global Eco preset.
   */
  fun stablePresenterProfile(
    forceLowLoad: Boolean,
    halfScaleEcoEnabled: Boolean,
    thermalConstrained: Boolean,
    effectiveRenderScale: Float,
  ): Boolean = forceLowLoad || halfScaleEcoEnabled || thermalConstrained ||
    effectiveRenderScale <= 0.5f

  /**
   * Choose the HLE output resolution before a game session starts. The native
   * Vulkan backend locks this value at its first valid DEVICE_CREATE and keeps
   * it across DEVICE_RESET, without changing guest CPU/vblank timing.
   */
  fun renderScale(
    preferredScale: Float,
    forceLowLoad: Boolean,
    thermalEnabled: Boolean,
    thermalStatus: Int?,
    moderateStatus: Int,
    severeStatus: Int,
    halfScaleEcoEnabled: Boolean = false,
  ): Float {
    // Keep the older 1x low-load behavior intact. The explicit half-scale
    // Eco profile is a stronger, independent ceiling and also applies when
    // Android thermal reporting is unavailable or the thermal manager is off.
    var effectiveScale = if (forceLowLoad) 1.0f else preferredScale
    if (halfScaleEcoEnabled) effectiveScale = minOf(effectiveScale, 0.5f)

    if (!thermalEnabled || thermalStatus == null || thermalStatus < moderateStatus) {
      return effectiveScale
    }
    val thermalLimit = if (thermalStatus >= severeStatus) 0.5f else 1.0f
    return minOf(effectiveScale, thermalLimit)
  }
}
