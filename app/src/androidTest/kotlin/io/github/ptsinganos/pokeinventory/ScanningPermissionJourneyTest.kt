package io.github.ptsinganos.pokeinventory

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScanningPermissionJourneyTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun opensPermissionExplanationAndReturnsToManualEntryWithoutCameraAccess() {
        assumeTrue(
            "Run with camera permission ungranted",
            compose.activity.checkSelfPermission(Manifest.permission.CAMERA) !=
                PackageManager.PERMISSION_GRANTED
        )
        compose.onNodeWithText("Allow camera access").assertDoesNotExist()
        compose.onNodeWithText("Scan a card").assertHasClickAction().performClick()
        compose.onNodeWithText(
            "Scan a card"
        ).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithText("manually", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Back to collection").assertHasClickAction().assertIsDisplayed()
        compose.onNodeWithText("Add holding").assertDoesNotExist()
        compose.onNodeWithText("Back to collection").performClick()
        compose.onNodeWithText("Scan a card").performClick()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Add holding").performClick()
        compose.onNodeWithText("Add a holding").assertIsDisplayed()
    }
}
