package com.elsewheremusic.app

import com.elsewheremusic.app.ui.night.resolveReducedMotion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReducedMotionTest {
  @Test
  fun phoneSettingWinsOverTheInAppSwitch() {
    assertTrue(resolveReducedMotion(systemAnimatorOff = true, inAppReduced = false))
    assertTrue(resolveReducedMotion(systemAnimatorOff = true, inAppReduced = true))
  }

  @Test
  fun inAppReducedAppliesWhenThePhoneStillAnimates() {
    assertTrue(resolveReducedMotion(systemAnimatorOff = false, inAppReduced = true))
    assertFalse(resolveReducedMotion(systemAnimatorOff = false, inAppReduced = false))
  }
}
