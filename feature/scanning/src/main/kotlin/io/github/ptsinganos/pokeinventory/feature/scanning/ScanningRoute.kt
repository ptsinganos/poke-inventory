@file:Suppress("ktlint:standard:function-naming") // Compose UI functions use PascalCase.

package io.github.ptsinganos.pokeinventory.feature.scanning

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private const val CAMERA_PERMISSION = Manifest.permission.CAMERA
private const val DENIED_WITHOUT_RATIONALE = "denied_without_rationale"

private enum class CameraPermission {
    INITIAL,
    DENIED,
    SETTINGS_REQUIRED,
    GRANTED
}

@Composable
fun ScanningRoute(onExit: () -> Unit, camera: @Composable () -> Unit) {
    val activity = checkNotNull(LocalActivity.current)
    val preferences = remember(activity) {
        activity.getSharedPreferences("scanning_permission", Context.MODE_PRIVATE)
    }
    var permission by remember(activity) {
        mutableStateOf(
            readCameraPermission(activity, preferences.getBoolean(DENIED_WITHOUT_RATIONALE, false))
        )
    }
    var requesting by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
            requesting = false
            // A canceled request has no result and should not be treated as a denial.
            results[CAMERA_PERMISSION]?.let { granted ->
                val blocked =
                    !granted && !activity.shouldShowRequestPermissionRationale(CAMERA_PERMISSION)
                preferences.edit().putBoolean(DENIED_WITHOUT_RATIONALE, blocked).apply()
                permission = readCameraPermission(activity, blocked)
            }
        }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permission =
            readCameraPermission(activity, preferences.getBoolean(DENIED_WITHOUT_RATIONALE, false))
        if (permission == CameraPermission.GRANTED || permission == CameraPermission.DENIED) {
            preferences.edit().remove(DENIED_WITHOUT_RATIONALE).apply()
        }
    }

    BackHandler(onBack = onExit)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        TextButton(onClick = onExit) {
            Text(stringResource(R.string.scanning_back))
        }
        Text(
            stringResource(R.string.scanning_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall
        )
        if (permission == CameraPermission.GRANTED) {
            camera()
        } else {
            PermissionContent(
                permission = permission,
                requesting = requesting,
                onRequest = {
                    requesting = true
                    launcher.launch(arrayOf(CAMERA_PERMISSION))
                },
                onSettings = {
                    activity.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            "package:${activity.packageName}".toUri()
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun PermissionContent(
    permission: CameraPermission,
    requesting: Boolean,
    onRequest: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val explanation = when (permission) {
            CameraPermission.SETTINGS_REQUIRED -> R.string.scanning_permission_settings_explanation
            CameraPermission.DENIED -> R.string.scanning_permission_denied
            else -> R.string.scanning_permission_explanation
        }
        Text(
            stringResource(explanation),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        if (permission == CameraPermission.SETTINGS_REQUIRED) {
            Button(onClick = onSettings) {
                Text(stringResource(R.string.scanning_open_settings))
            }
        } else {
            Button(onClick = onRequest, enabled = !requesting) {
                Text(stringResource(R.string.scanning_allow_camera))
            }
        }
    }
}

private fun readCameraPermission(activity: Activity, blocked: Boolean): CameraPermission = when {
    activity.checkSelfPermission(
        CAMERA_PERMISSION
    ) == PackageManager.PERMISSION_GRANTED -> CameraPermission.GRANTED

    activity.shouldShowRequestPermissionRationale(CAMERA_PERMISSION) -> CameraPermission.DENIED

    blocked -> CameraPermission.SETTINGS_REQUIRED

    else -> CameraPermission.INITIAL
}
