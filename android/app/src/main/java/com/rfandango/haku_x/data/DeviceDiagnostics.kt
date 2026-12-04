package com.rfandango.haku_x.data

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import com.rfandango.haku_x.GpuDriverHelper

/**
 * A read-only snapshot of Android's publicly exposed device capabilities.
 * GPU family detection is deliberately labelled as a heuristic: Android does
 * not expose a universal, reliable GPU-name API to an ordinary application.
 */
data class DeviceDiagnostics(
  val device: String,
  val androidVersion: String,
  val chipset: String,
  val abi: String,
  val gpuFamily: String,
  val vulkan: String,
  val ram: String,
  val appMemoryClass: String,
  val lowRamDevice: Boolean,
  val forceLowLoadEnabled: Boolean,
  val adaptiveThermalManagementEnabled: Boolean,
  val sustainedPerformanceSupported: Boolean,
  val thermalStatus: Int?,
  val thermalLabel: String,
) {
  val shortSummary: String
    get() = "$gpuFamily · $vulkan · $thermalLabel"

  fun asReport(): String = buildString {
    appendLine("Xbx16 device compatibility report")
    appendLine("Device: $device")
    appendLine("Android: $androidVersion")
    appendLine("SoC: $chipset")
    appendLine("ABI: $abi")
    appendLine("GPU: $gpuFamily")
    appendLine("Vulkan: $vulkan")
    appendLine("RAM: $ram")
    appendLine("App memory class: $appMemoryClass")
    appendLine("Android low-RAM classification: ${if (lowRamDevice) "yes" else "no"}")
    appendLine("Thermal status: $thermalLabel")
    appendLine("Adaptive thermal management: ${if (adaptiveThermalManagementEnabled) "enabled" else "disabled"}")
    appendLine("Android sustained-performance support: ${if (sustainedPerformanceSupported) "yes" else "no / unavailable"}")
    appendLine("Force low-load for every game: ${if (forceLowLoadEnabled) "enabled" else "disabled"}")
    appendLine("When adaptive management is enabled, the next launch selects at most 1x at MODERATE or 0.5x at SEVERE thermal status. Vulkan render scale and bilinear presentation remain locked for the complete game session, including HLE GPU DEVICE_RESET.")
    appendLine()
    appendLine("Recommended starting profile: native 1x render scale, uncapped frame rate off, FXAA off, bilinear upscaling.")
    appendLine(
      if (forceLowLoadEnabled) {
        "The low-load limits are enforced at game launch. Saved per-game values remain stored and are restored when enforcement is turned off."
      } else {
        "These are global settings. A game's saved overrides can take priority unless Force low-load for every game is enabled."
      }
    )
    append(when {
      gpuFamily.startsWith("Mali") -> "GPU guidance: keep the device's system Vulkan driver unless a package is confirmed for this exact Mali device. Do not use an Adreno Turnip package."
      gpuFamily.startsWith("Adreno") -> "GPU guidance: start with the system Vulkan driver; only test a Turnip package built for this Adreno generation, and keep a way to revert."
      else -> "GPU guidance: GPU family could not be confirmed; keep the system Vulkan driver and avoid experimental driver packages."
    })
  }

  val thermalNeedsAttention: Boolean
    get() = thermalStatus != null && thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE

  companion object {
    fun read(context: Context): DeviceDiagnostics {
      val app = context.applicationContext
      val pm = app.packageManager
      val features = pm.systemAvailableFeatures.orEmpty().associateBy { it.name }
      val vulkanVersion = features[PackageManager.FEATURE_VULKAN_HARDWARE_VERSION]?.version
      val vulkanLevel = features[PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL]?.version
      val hasVulkan = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) ||
        pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION)

      val activityManager = app.getSystemService(ActivityManager::class.java)
      val memoryInfo = ActivityManager.MemoryInfo().also { info ->
        runCatching { activityManager?.getMemoryInfo(info) }
      }
      val totalRamMb = memoryInfo.totalMem.takeIf { it > 0L }?.div(MB)
      val thermal = readThermalStatus(app)
      val powerManager = app.getSystemService(PowerManager::class.java)
      val sustainedSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
        runCatching { powerManager?.isSustainedPerformanceModeSupported == true }.getOrDefault(false)
      val appPrefs = AppPrefs(app)

      val chipset = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
          .filter { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
          .joinToString(" ")
          .ifBlank { Build.HARDWARE }
      } else {
        Build.HARDWARE.ifBlank { "Not reported" }
      }

      val gpu = when {
        GpuDriverHelper.isMali() -> "Mali family (device-node heuristic)"
        GpuDriverHelper.isAdreno() -> "Adreno family (device-node heuristic)"
        else -> "Not identified by Android"
      }

      val vulkanText = when {
        !hasVulkan -> "Not declared by Android"
        vulkanVersion != null && vulkanVersion > 0 -> "${formatVulkanVersion(vulkanVersion)} (system feature)"
        vulkanLevel != null -> "Supported (hardware level $vulkanLevel; version not reported)"
        else -> "Declared; version not reported"
      }

      return DeviceDiagnostics(
        device = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        chipset = chipset,
        abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Not reported",
        gpuFamily = gpu,
        vulkan = vulkanText,
        ram = totalRamMb?.let { "${it} MB" } ?: "Not reported",
        appMemoryClass = activityManager?.memoryClass?.let { "$it MB" } ?: "Not reported",
        lowRamDevice = activityManager?.isLowRamDevice ?: false,
        forceLowLoadEnabled = appPrefs.forceLowLoadForAllGames,
        adaptiveThermalManagementEnabled = appPrefs.adaptiveThermalManagementEnabled,
        sustainedPerformanceSupported = sustainedSupported,
        thermalStatus = thermal,
        thermalLabel = thermalLabel(thermal),
      )
    }

    private fun readThermalStatus(context: Context): Int? {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
      val power = context.getSystemService(PowerManager::class.java) ?: return null
      return runCatching { power.currentThermalStatus }.getOrNull()
    }

    private fun thermalLabel(status: Int?): String = when (status) {
      null -> "Unavailable on this Android version/device"
      PowerManager.THERMAL_STATUS_NONE -> "Normal"
      PowerManager.THERMAL_STATUS_LIGHT -> "Slightly warm"
      PowerManager.THERMAL_STATUS_MODERATE -> "Moderate — reduce load and allow cooling"
      PowerManager.THERMAL_STATUS_SEVERE -> "Severe — stop the game and cool the device"
      PowerManager.THERMAL_STATUS_CRITICAL -> "Critical — stop the game immediately"
      PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency — stop using the emulator"
      PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown threshold reported"
      else -> "Unknown ($status)"
    }

    /** Android reports the Vulkan API version in Vulkan's packed integer format. */
    private fun formatVulkanVersion(version: Int): String {
      val major = (version ushr 22) and 0x7f
      val minor = (version ushr 12) and 0x3ff
      val patch = version and 0xfff
      return "Vulkan $major.$minor.$patch"
    }

    private const val MB = 1024L * 1024L
  }
}
