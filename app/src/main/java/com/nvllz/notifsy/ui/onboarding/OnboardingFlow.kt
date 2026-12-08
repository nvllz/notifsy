package com.nvllz.notifsy.ui.onboarding

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.nvllz.notifsy.R
import com.nvllz.notifsy.ui.components.CircleIconButton
import com.nvllz.notifsy.ui.components.PrimaryButton
import com.nvllz.notifsy.ui.components.SecondaryButton
import com.nvllz.notifsy.ui.components.SettingGroup
import com.nvllz.notifsy.ui.components.SettingRow
import com.nvllz.notifsy.ui.theme.Chivo
import com.nvllz.notifsy.ui.theme.NotifsyTheme

private enum class OnboardingStep { WELCOME, NOTIFICATIONS, BATTERY }

private data class OnboardingFeature(
    val icon: Int,
    val title: Int,
    val summary: Int,
    val iconSize: Int = 24,
)

private val welcomeFeatures = listOf(
    OnboardingFeature(
        R.drawable.ic_launcher_debug_foreground,
        R.string.onboarding_feature_quick_title,
        R.string.onboarding_feature_quick_body,
        iconSize = 48,
    ),
    OnboardingFeature(
        R.drawable.ic_lock,
        R.string.onboarding_feature_privacy_title,
        R.string.onboarding_feature_privacy_body,
    ),
    OnboardingFeature(
        R.drawable.ic_badge_hourglass,
        R.string.onboarding_feature_temporary_title,
        R.string.onboarding_feature_temporary_body,
    ),
    OnboardingFeature(
        R.drawable.ic_repeat,
        R.string.onboarding_feature_flexible_title,
        R.string.onboarding_feature_flexible_body,
    ),
)

@Composable
internal fun OnboardingFlow(onFinished: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var notificationsOn by remember { mutableStateOf(notificationsAllowed(context)) }
    var notificationsAsked by rememberSaveable { mutableStateOf(false) }
    var batteryExempt by remember { mutableStateOf(isBatteryExempt(context)) }

    LifecycleResumeEffect(Unit) {
        notificationsOn = notificationsAllowed(context)
        batteryExempt = isBatteryExempt(context)
        resumeTick++
        onPauseOrDispose { }
    }

    val needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED
    val canAskNotifications = remember(resumeTick, notificationsAsked, needsNotificationPermission) {
        needsNotificationPermission && (
            !notificationsAsked || activity == null ||
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
            )
    }
    val notificationsBlocked = needsNotificationPermission &&
        notificationsAsked && !canAskNotifications
    val notificationSummary = when {
        notificationsOn -> R.string.onboarding_status_on
        notificationsBlocked -> R.string.onboarding_status_blocked
        else -> R.string.onboarding_status_off
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        notificationsAsked = true
        notificationsOn = notificationsAllowed(context)
        resumeTick++
    }

    val batteryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        batteryExempt = isBatteryExempt(context)
        resumeTick++
    }

    fun askNotifications() {
        if (canAskNotifications) {
            notificationsAsked = true
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationsAsked = true
            openNotificationSettings(context)
        }
    }

    fun requestBatteryExemption() {
        val packageUri = Uri.parse("package:${context.packageName}")
        val candidates = listOf(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
        )
        for (intent in candidates) {
            if (runCatching { batteryLauncher.launch(intent) }.isSuccess) return
        }
    }

    BackHandler(enabled = stepIndex > 0) { stepIndex-- }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        OnboardingTopRow(
            step = stepIndex,
            count = OnboardingStep.entries.size,
            onBack = { stepIndex-- },
        )
        AnimatedContent(
            targetState = stepIndex,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val direction = if (targetState >= initialState) 1 else -1
                (
                    slideInHorizontally(
                        tween(280, easing = FastOutSlowInEasing),
                    ) { direction * it } + fadeIn(tween(160))
                    ).togetherWith(
                    slideOutHorizontally(
                        tween(280, easing = FastOutSlowInEasing),
                    ) { -direction * it } + fadeOut(tween(160)),
                )
            },
            label = "onboarding_page",
        ) { index ->
            when (OnboardingStep.entries[index]) {
                OnboardingStep.WELCOME -> WelcomePage(onNext = { stepIndex = 1 })
                OnboardingStep.NOTIFICATIONS -> NotificationsPage(
                    notificationsOn = notificationsOn,
                    summary = notificationSummary,
                    canAsk = canAskNotifications,
                    onAllow = { askNotifications() },
                    onNext = { stepIndex = 2 },
                )
                OnboardingStep.BATTERY -> BatteryPage(
                    exempt = batteryExempt,
                    onAllow = { requestBatteryExemption() },
                    onFinish = onFinished,
                )
            }
        }
    }
}

@Composable
private fun OnboardingTopRow(step: Int, count: Int, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (step > 0) {
            CircleIconButton(onClick = onBack) {
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    stringResource(R.string.back),
                    Modifier.size(24.dp).rotate(180f),
                )
            }
        } else {
            Spacer(Modifier.size(48.dp))
        }
        Spacer(Modifier.weight(1f))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(count) { index ->
                val active = index == step
                val width by animateDpAsState(
                    targetValue = if (active) 18.dp else 6.dp,
                    animationSpec = tween(200),
                    label = "onboarding_dot",
                )
                Box(
                    Modifier.width(width).height(6.dp).clip(CircleShape)
                        .background(
                            if (active) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                            },
                        ),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.size(48.dp))
    }
}

@Composable
private fun OnboardingPage(
    bodyArrangement: Arrangement.Vertical = Arrangement.Top,
    body: @Composable ColumnScope.() -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 16.dp),
                verticalArrangement = bodyArrangement,
                content = body,
            )
        }
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = actions,
        )
    }
}

@Composable
private fun PageText(label: String, title: String, body: String) {
    Text(
        label.uppercase(),
        fontSize = 12.sp,
        letterSpacing = 2.sp,
        fontWeight = FontWeight.SemiBold,
        color = NotifsyTheme.colors.accent,
        modifier = Modifier.padding(top = 16.dp),
    )
    Text(
        title,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp),
    )
    Text(
        body,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Light,
        modifier = Modifier.padding(top = 10.dp, bottom = 16.dp),
    )
}

@Composable
private fun PageNote(text: String, center: Boolean = false) {
    Text(
        text,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = NotifsyTheme.colors.accent,
        textAlign = if (center) TextAlign.Center else null,
        style = TextStyle(
            lineBreak = LineBreak(
                strictness = LineBreak.Strictness.Default,
                wordBreak = LineBreak.WordBreak.Default,
                strategy = LineBreak.Strategy.Balanced,
            ),
        ),
        modifier = Modifier
            .then(if (center) Modifier.fillMaxWidth() else Modifier)
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 8.dp),
    )
}

@Composable
private fun StatusMark(on: Boolean) {
    val ink = MaterialTheme.colorScheme.onSurface
    val description = stringResource(
        if (on) R.string.onboarding_status_on else R.string.onboarding_status_off,
    )
    val fill by animateColorAsState(
        if (on) ink else ink.copy(alpha = 0.08f),
        tween(250),
        label = "onboarding_status_fill",
    )
    val check by animateFloatAsState(
        if (on) 1f else 0f,
        tween(250),
        label = "onboarding_status_check",
    )
    Box(
        Modifier.size(28.dp).clip(CircleShape)
            .background(fill)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_check),
            null,
            tint = NotifsyTheme.colors.background,
            modifier = Modifier.size(16.dp).graphicsLayer { alpha = check },
        )
    }
}

@Composable
private fun WelcomePage(onNext: () -> Unit) {
    OnboardingPage(
        bodyArrangement = Arrangement.SpaceBetween,
        body = {
            Column(
                Modifier.padding(top = 20.dp)
                    .semantics(mergeDescendants = true) { heading() },
            ) {
                Text(
                    stringResource(R.string.app_name),
                    style = TextStyle(
                        fontFamily = Chivo,
                        fontWeight = FontWeight.Bold,
                        fontSize = 44.sp,
                        lineHeight = 50.sp,
                    ),
                )
                Text(
                    stringResource(R.string.onboarding_welcome_headline),
                    style = TextStyle(
                        fontFamily = Chivo,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 26.sp,
                        lineHeight = 32.sp,
                        color = NotifsyTheme.colors.accent,
                    ),
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                )
            }
            FeatureList()
            Spacer(Modifier)
        },
        actions = {
            PrimaryButton(
                stringResource(R.string.onboarding_get_started),
                onNext,
                Modifier.fillMaxWidth(),
            )
        },
    )
}

@Composable
private fun FeatureList() {
    SettingGroup {
        welcomeFeatures.forEachIndexed { index, feature ->
            if (index > 0) {
                Box(
                    Modifier.fillMaxWidth().padding(start = 80.dp, end = 20.dp).height(1.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                )
            }
            FeatureRow(feature)
        }
    }
}

@Composable
private fun FeatureRow(feature: OnboardingFeature) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth()
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = 16.dp, vertical = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape)
                .background(ink.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(feature.icon),
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(feature.iconSize.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(feature.title),
                fontFamily = Chivo,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 21.sp,
            )
            Text(
                stringResource(feature.summary),
                fontSize = 14.sp,
                lineHeight = 19.sp,
                color = NotifsyTheme.colors.accent,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun NotificationsPage(
    notificationsOn: Boolean,
    summary: Int,
    canAsk: Boolean,
    onAllow: () -> Unit,
    onNext: () -> Unit,
) {
    OnboardingPage(
        body = {
            PageText(
                stringResource(R.string.onboarding_notifications_row),
                stringResource(R.string.onboarding_notifications_title),
                stringResource(R.string.onboarding_notifications_body),
            )
            Spacer(Modifier.height(8.dp))
            SettingGroup {
                SettingRow(
                    title = stringResource(R.string.onboarding_notifications_row),
                    summary = stringResource(summary),
                    icon = R.drawable.ic_notifications,
                    onClick = if (notificationsOn) null else onAllow,
                    trailing = { StatusMark(notificationsOn) },
                )
            }
        },
        actions = {
            if (notificationsOn) {
                PrimaryButton(
                    stringResource(R.string.onboarding_continue),
                    onNext,
                    Modifier.fillMaxWidth(),
                )
            } else {
                PrimaryButton(
                    stringResource(
                        if (canAsk) {
                            R.string.onboarding_allow_notifications
                        } else {
                            R.string.onboarding_open_settings
                        },
                    ),
                    onAllow,
                    Modifier.fillMaxWidth(),
                )
                SecondaryButton(
                    stringResource(R.string.onboarding_not_now),
                    onNext,
                    Modifier.fillMaxWidth(),
                )
            }
        },
    )
}

@Composable
private fun BatteryPage(
    exempt: Boolean,
    onAllow: () -> Unit,
    onFinish: () -> Unit,
) {
    OnboardingPage(
        body = {
            PageText(
                stringResource(R.string.onboarding_battery_label),
                stringResource(R.string.onboarding_battery_title),
                stringResource(R.string.onboarding_battery_body),
            )
            Spacer(Modifier.height(8.dp))
            SettingGroup {
                SettingRow(
                    title = stringResource(R.string.setting_battery_optimization),
                    summary = stringResource(
                        if (exempt) {
                            R.string.onboarding_battery_on
                        } else {
                            R.string.onboarding_battery_off
                        },
                    ),
                    icon = R.drawable.ic_battery,
                    onClick = if (exempt) null else onAllow,
                    trailing = { StatusMark(exempt) },
                )
            }
            PageNote(
                stringResource(R.string.onboarding_battery_note),
                center = true,
            )
        },
        actions = {
            if (exempt) {
                PrimaryButton(
                    stringResource(R.string.action_done),
                    onFinish,
                    Modifier.fillMaxWidth(),
                )
            } else {
                PrimaryButton(
                    stringResource(R.string.onboarding_allow),
                    onAllow,
                    Modifier.fillMaxWidth(),
                )
                SecondaryButton(
                    stringResource(R.string.onboarding_not_now),
                    onFinish,
                    Modifier.fillMaxWidth(),
                )
            }
        },
    )
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun notificationsAllowed(context: Context): Boolean {
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
}

private fun isBatteryExempt(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)
        .isIgnoringBatteryOptimizations(context.packageName)

private fun openNotificationSettings(context: Context) {
    val primary = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    if (runCatching { context.startActivity(primary) }.isFailure) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        }
    }
}
