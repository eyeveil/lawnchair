package app.lawnchair.ui.preferences.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import app.lawnchair.predictions.UsageStatsRanker
import app.lawnchair.util.lifecycleState
import com.android.launcher3.R

/** Whether the app has usage access, checked again each time the screen resumes. */
@Composable
fun rememberHasUsageAccess(): Boolean {
    val context = LocalContext.current
    val hasUsageAccess = remember { mutableStateOf(UsageStatsRanker.hasUsageAccess(context)) }
    if (lifecycleState().isAtLeast(Lifecycle.State.RESUMED)) {
        DisposableEffect(context) {
            hasUsageAccess.value = UsageStatsRanker.hasUsageAccess(context)
            onDispose {}
        }
    }
    return hasUsageAccess.value
}

/** Explains why usage access is needed and opens the system usage access settings. */
@Composable
fun UsageAccessPermissionDialog(
    text: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    PermissionDialog(
        title = stringResource(id = R.string.missing_usage_access_label),
        text = text,
        isPermanentlyDenied = true,
        onConfirm = {},
        onDismiss = onDismiss,
        onGoToSettings = {
            onDismiss()
            val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                try {
                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                } catch (_: Exception) {}
            }
        },
    )
}
