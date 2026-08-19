package app.stow.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.stow.R
import rikka.shizuku.Shizuku

@Composable
fun SetupStrip(
    accessibilityEnabled: Boolean,
    shizukuReady: Boolean,
    applyTarget: Boolean,
    usageStatsGranted: Boolean,
    shizukuBinderAlive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(
            text = stringResource(
                if (accessibilityEnabled) R.string.accessibility_on else R.string.accessibility_off,
            ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.clickable {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
        )
        Text(
            text = stringResource(
                if (shizukuReady) R.string.shizuku_ready else R.string.shizuku_not_ready,
            ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.clickable {
                if (shizukuBinderAlive && !shizukuReady) {
                    try {
                        Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
                    } catch (_: Throwable) {
                    }
                }
            },
        )
        Text(
            text = stringResource(
                if (applyTarget) R.string.apply_target_yes else R.string.apply_target_no,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(
                if (usageStatsGranted) R.string.usage_stats_on else R.string.usage_stats_off,
            ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.clickable {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            },
        )
    }
}

private const val SHIZUKU_REQUEST_CODE = 0
