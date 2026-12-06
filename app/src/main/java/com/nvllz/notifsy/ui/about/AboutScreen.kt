package com.nvllz.notifsy.ui.about

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nvllz.notifsy.BuildConfig
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.components.ScreenHeader
import com.nvllz.notifsy.ui.components.SettingDivider
import com.nvllz.notifsy.ui.components.SettingGroup
import com.nvllz.notifsy.ui.components.SettingRow
import com.nvllz.notifsy.ui.theme.Chivo
import com.nvllz.notifsy.ui.theme.NotifsyTheme

private const val URL_REPO = "https://github.com/nvllz/notifsy"
private const val URL_RELEASES = "$URL_REPO/releases"
private const val URL_ISSUES = "$URL_REPO/issues"
private const val URL_AUTHOR = "https://github.com/nvllz"

private val APP_ICON = R.drawable.ic_launcher_mono_foreground

@Composable
fun AboutScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val colors = NotifsyTheme.colors
    val context = LocalContext.current
    fun open(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        ScreenHeader(stringResource(R.string.about_title), onBack)

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(96.dp).clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(APP_ICON),
                        null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.requiredSize(106.dp),
                    )
                }
                Text(
                    stringResource(R.string.app_name),
                    modifier = Modifier.padding(top = 16.dp),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = Chivo,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .clip(CircleShape)
                        .background(colors.muted)
                        .border(1.dp, colors.accent.copy(alpha = 0.3f), CircleShape)
                        .clickable(role = Role.Button) { open(URL_RELEASES) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                )
            }

            SettingGroup {
                SettingRow(
                    title = stringResource(R.string.about_source_code),
                    summary = stringResource(R.string.about_source_code_summary),
                    icon = R.drawable.ic_about_code,
                    onClick = { open(URL_REPO) },
                )
                SettingDivider()
                SettingRow(
                    title = stringResource(R.string.about_report_bug),
                    icon = R.drawable.ic_about_bug,
                    onClick = { open(URL_ISSUES) },
                )
                SettingDivider()
                SettingRow(
                    title = stringResource(R.string.about_author),
                    summary = stringResource(R.string.about_author_summary),
                    icon = R.drawable.ic_about_author,
                    onClick = { open(URL_AUTHOR) },
                )
            }

            Spacer(Modifier.navigationBarsPadding().height(24.dp))
        }
    }
}
