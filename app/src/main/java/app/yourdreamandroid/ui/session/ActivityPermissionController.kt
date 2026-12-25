package app.yourdreamandroid.ui.session

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class PermissionUiState(
    val microphone: PermissionAccess = PermissionAccess.Request,
    val notification: PermissionAccess? = null,
)

internal class ActivityPermissionController(private val activity: ComponentActivity) {
    private val history by lazy { activity.getPreferences(Context.MODE_PRIVATE) }
    private val mutableState = MutableStateFlow(PermissionUiState())
    val state = mutableState.asStateFlow()

    private val startupLauncher = activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    private val notificationLauncher = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    fun refresh(): PermissionUiState {
        val permissions = PermissionUiState(
            microphone = accessFor(Manifest.permission.RECORD_AUDIO),
            notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                accessFor(Manifest.permission.POST_NOTIFICATIONS)
            } else null,
        )
        mutableState.value = permissions
        return permissions
    }

    fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun requestStartupPermissions() {
        val microphone = accessFor(Manifest.permission.RECORD_AUDIO)
        if (microphone == PermissionAccess.Settings) {
            openSettings()
            return
        }
        val requested = buildList {
            if (microphone == PermissionAccess.Request || microphone == PermissionAccess.Retry) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val notification = accessFor(Manifest.permission.POST_NOTIFICATIONS)
                if (notification == PermissionAccess.Request || notification == PermissionAccess.Retry) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
        if (requested.isEmpty()) {
            refresh()
            return
        }
        val editor = history.edit()
        requested.forEach { editor.putBoolean(it, true) }
        editor.apply()
        startupLauncher.launch(requested.toTypedArray())
    }

    fun requestNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            request(Manifest.permission.POST_NOTIFICATIONS, notificationLauncher::launch)
        }
    }

    private fun accessFor(permission: String): PermissionAccess = PermissionAccess.from(
        granted = ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED,
        showRationale = activity.shouldShowRequestPermissionRationale(permission),
        requestedBefore = history.getBoolean(permission, false),
    )

    private fun request(permission: String, launch: (String) -> Unit) {
        when (accessFor(permission)) {
            PermissionAccess.Request, PermissionAccess.Retry -> {
                history.edit().putBoolean(permission, true).apply()
                launch(permission)
            }
            PermissionAccess.Settings -> openSettings()
            PermissionAccess.Granted -> refresh()
        }
    }

    private fun openSettings() {
        activity.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)),
        )
    }
}
