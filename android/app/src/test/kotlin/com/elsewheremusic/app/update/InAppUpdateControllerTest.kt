package com.elsewheremusic.app.update

import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InAppUpdateControllerTest {

  @Test
  fun `shouldOfferFlexibleUpdate returns true only when available, allowed, and not yet prompted`() {
    assertTrue(
      shouldOfferFlexibleUpdate(
        availability = UpdateAvailability.UPDATE_AVAILABLE,
        flexibleAllowed = true,
        alreadyPrompted = false,
      ),
    )
    assertFalse(
      shouldOfferFlexibleUpdate(
        availability = UpdateAvailability.UPDATE_NOT_AVAILABLE,
        flexibleAllowed = true,
        alreadyPrompted = false,
      ),
    )
    assertFalse(
      shouldOfferFlexibleUpdate(
        availability = UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS,
        flexibleAllowed = true,
        alreadyPrompted = false,
      ),
    )
    assertFalse(
      shouldOfferFlexibleUpdate(
        availability = UpdateAvailability.UPDATE_AVAILABLE,
        flexibleAllowed = false,
        alreadyPrompted = false,
      ),
    )
    assertFalse(
      shouldOfferFlexibleUpdate(
        availability = UpdateAvailability.UPDATE_AVAILABLE,
        flexibleAllowed = true,
        alreadyPrompted = true,
      ),
    )
  }

  @Test
  fun `isUpdateReadyToInstall returns true only when downloaded`() {
    assertTrue(isUpdateReadyToInstall(InstallStatus.DOWNLOADED))
    assertFalse(isUpdateReadyToInstall(InstallStatus.DOWNLOADING))
    assertFalse(isUpdateReadyToInstall(InstallStatus.PENDING))
    assertFalse(isUpdateReadyToInstall(InstallStatus.INSTALLED))
    assertFalse(isUpdateReadyToInstall(InstallStatus.CANCELED))
    assertFalse(isUpdateReadyToInstall(InstallStatus.FAILED))
  }

  @Test
  fun `update files contain zero hardcoded Color hex literals`() {
    val files = listOf(
      "src/main/kotlin/com/elsewheremusic/app/update/InAppUpdateController.kt",
      "src/main/kotlin/com/elsewheremusic/app/ui/night/NightRoot.kt",
    )
    files.forEach { rel ->
      val file = listOf(File(rel), File("app/$rel"), File("android/app/$rel")).firstOrNull { it.exists() }
      assertNotNull("Missing file: $rel (cwd=${File(".").absolutePath})", file)
      val content = file!!.readText()
      assertFalse("Hardcoded Color(0x literal found in $rel", content.contains("Color(0x"))
    }
  }
}
