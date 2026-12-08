package org.vita3k.emulator.data

/**
 * Conservative renderer presets for Attack on Titan: Wings of Freedom on
 * MediaTek Helio G88 devices (Mali-G52 MC2).
 *
 * These presets only write existing Vita3K settings. They do not alter the
 * renderer implementation or promise a fixed frame rate.
 */
internal object HelioG88PerformanceProfiles {

    /**
     * Compatibility-first Vulkan setup:
     * - keep the standard, lower-memory renderer accuracy path;
     * - reduce the Vita 960x544 target to 0.625x (600x340);
     * - avoid optional GPU memory-mapping extensions on Mali at boot;
     * - retain shader/pipeline caches to reduce repeat compilation stutter.
     */
    fun applyStableVulkan(config: EmulatorConfig) {
        with(config) {
            modulesMode = 0
            cpuOpt = true
            backendRenderer = "Vulkan"
            customDriverName = ""
            highAccuracy = false
            resolutionMultiplier = 0.625f
            outputResolutionHeight = 0
            disableSurfaceSync = false
            screenFilter = "Nearest"
            memoryMapping = "disabled"
            vSync = true
            anisotropicFiltering = 1
            asyncPipelineCompilation = true
            shaderCache = true
            textureCache = true
            exportTextures = false
            importTextures = false
            spirvShader = false
            turboMode = false
            validationLayer = false
            showCompileShaders = false
        }
    }

    /**
     * Lower-load OpenGL fallback for devices where Vulkan fails to initialize,
     * produces a black screen, or repeatedly crashes during game startup.
     */
    fun applyOpenGlFallback(config: EmulatorConfig) {
        with(config) {
            modulesMode = 0
            cpuOpt = true
            backendRenderer = "OpenGL"
            customDriverName = ""
            highAccuracy = false
            resolutionMultiplier = 0.5f
            outputResolutionHeight = 0
            disableSurfaceSync = false
            screenFilter = "Nearest"
            memoryMapping = "disabled"
            vSync = true
            anisotropicFiltering = 1
            asyncPipelineCompilation = true
            shaderCache = true
            textureCache = true
            exportTextures = false
            importTextures = false
            spirvShader = false
            turboMode = false
            validationLayer = false
            showCompileShaders = false
        }
    }
}
