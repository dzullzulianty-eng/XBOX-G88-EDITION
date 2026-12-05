package com.rfandango.haku_x

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuOpenGateTest {
  @Test fun firstExplicitRequestOpensMenu() {
    val gate = MenuOpenGate()
    assertTrue(gate.tryOpen(nowMs = 1_000L, dialogAlreadyShowing = false))
  }

  @Test fun visibleMenuRejectsDuplicateBackAndGuideRequests() {
    val gate = MenuOpenGate()
    assertTrue(gate.tryOpen(nowMs = 1_000L, dialogAlreadyShowing = false))
    assertFalse(gate.tryOpen(nowMs = 1_050L, dialogAlreadyShowing = true))
  }

  @Test fun repeatedRoutesAreDebouncedAfterDialogDismisses() {
    val gate = MenuOpenGate()
    assertTrue(gate.tryOpen(nowMs = 1_000L, dialogAlreadyShowing = false))
    assertFalse(gate.tryOpen(nowMs = 1_100L, dialogAlreadyShowing = false))
    assertTrue(gate.tryOpen(nowMs = 1_500L, dialogAlreadyShowing = false))
  }

  @Test fun menuCanBeOpenedAgainAfterDebounceWindow() {
    val gate = MenuOpenGate()
    assertTrue(gate.tryOpen(nowMs = 1_000L, dialogAlreadyShowing = false))
    assertTrue(gate.tryOpen(nowMs = 2_000L, dialogAlreadyShowing = false))
  }
}
