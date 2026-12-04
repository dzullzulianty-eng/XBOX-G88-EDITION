package com.rfandango.haku_x.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptivePerformancePolicyTest {
  @Test fun framePacingUsesXboxRefreshRate() {
    assertEquals(50, AdaptivePerformancePolicy.surfaceRateHint(true, 50))
    assertEquals(60, AdaptivePerformancePolicy.surfaceRateHint(true, 60))
    assertEquals(120, AdaptivePerformancePolicy.surfaceRateHint(true, 120))
    assertEquals(240, AdaptivePerformancePolicy.surfaceRateHint(true, 240))
  }

  @Test fun invalidFrameRateFallsBackToSixty() {
    assertEquals(60, AdaptivePerformancePolicy.surfaceRateHint(true, 0))
    assertEquals(60, AdaptivePerformancePolicy.surfaceRateHint(true, 500))
  }

  @Test fun halfScaleAlwaysLocksStableBilinearPresenter() {
    assertTrue(
      AdaptivePerformancePolicy.stablePresenterProfile(
        forceLowLoad = false,
        halfScaleEcoEnabled = false,
        thermalConstrained = false,
        effectiveRenderScale = 0.5f,
      ),
    )
    assertFalse(
      AdaptivePerformancePolicy.stablePresenterProfile(
        forceLowLoad = false,
        halfScaleEcoEnabled = false,
        thermalConstrained = false,
        effectiveRenderScale = 1.0f,
      ),
    )
  }

  @Test fun lowLoadAndThermalProfilesAlsoLockPresenter() {
    assertTrue(AdaptivePerformancePolicy.stablePresenterProfile(true, false, false, 1.0f))
    assertTrue(AdaptivePerformancePolicy.stablePresenterProfile(false, false, true, 1.0f))
    assertTrue(AdaptivePerformancePolicy.stablePresenterProfile(false, true, false, 1.0f))
  }

  @Test fun disabledFramePacingClearsSurfaceHint() {
    assertEquals(0, AdaptivePerformancePolicy.surfaceRateHint(false, 60))
  }

  @Test fun thermalPolicyKeepsPreferredScaleWhileCool() {
    assertEquals(
      2.0f,
      AdaptivePerformancePolicy.renderScale(2.0f, false, true, 1, 2, 3),
      0.0001f,
    )
  }

  @Test fun moderateThermalStatusCapsScaleAtOneX() {
    assertEquals(
      1.0f,
      AdaptivePerformancePolicy.renderScale(3.0f, false, true, 2, 2, 3),
      0.0001f,
    )
  }

  @Test fun severeThermalStatusCapsScaleAtHalfX() {
    assertEquals(
      0.5f,
      AdaptivePerformancePolicy.renderScale(3.0f, false, true, 3, 2, 3),
      0.0001f,
    )
  }

  @Test fun forceLowLoadIsPreservedAndThermalCanEscalateFurther() {
    assertEquals(
      1.0f,
      AdaptivePerformancePolicy.renderScale(4.0f, true, true, 2, 2, 3),
      0.0001f,
    )
    assertEquals(
      0.5f,
      AdaptivePerformancePolicy.renderScale(4.0f, true, true, 3, 2, 3),
      0.0001f,
    )
  }


  @Test fun halfScaleEcoForcesQuarterPixelAreaEvenWhenCool() {
    assertEquals(
      0.5f,
      AdaptivePerformancePolicy.renderScale(
        preferredScale = 3.0f,
        forceLowLoad = false,
        thermalEnabled = true,
        thermalStatus = 0,
        moderateStatus = 2,
        severeStatus = 3,
        halfScaleEcoEnabled = true,
      ),
      0.0001f,
    )
  }

  @Test fun halfScaleEcoWorksWhenThermalMonitoringIsUnavailable() {
    assertEquals(
      0.5f,
      AdaptivePerformancePolicy.renderScale(
        preferredScale = 2.0f,
        forceLowLoad = false,
        thermalEnabled = false,
        thermalStatus = null,
        moderateStatus = 2,
        severeStatus = 3,
        halfScaleEcoEnabled = true,
      ),
      0.0001f,
    )
  }

  @Test fun halfScaleEcoOverridesPerGameScaleAndOlderLowLoadCeiling() {
    assertEquals(
      0.5f,
      AdaptivePerformancePolicy.renderScale(
        preferredScale = 4.0f,
        forceLowLoad = true,
        thermalEnabled = true,
        thermalStatus = 1,
        moderateStatus = 2,
        severeStatus = 3,
        halfScaleEcoEnabled = true,
      ),
      0.0001f,
    )
  }

  @Test fun thermalRecoveryDoesNotLiftExplicitHalfScaleEco() {
    assertEquals(
      0.5f,
      AdaptivePerformancePolicy.renderScale(
        preferredScale = 2.0f,
        forceLowLoad = false,
        thermalEnabled = true,
        thermalStatus = 0,
        moderateStatus = 2,
        severeStatus = 3,
        halfScaleEcoEnabled = true,
      ),
      0.0001f,
    )
  }

  @Test fun thermalPolicyDoesNotOverrideWhenDisabled() {
    assertEquals(
      3.0f,
      AdaptivePerformancePolicy.renderScale(3.0f, false, false, 4, 2, 3),
      0.0001f,
    )
  }
}
