package com.nvllz.notifsy.ui.archived

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.Reminder
import com.nvllz.notifsy.ui.components.ReminderGroupItem
import com.nvllz.notifsy.ui.components.ReminderOverviewDialog
import com.nvllz.notifsy.ui.components.ScreenHeader
import com.nvllz.notifsy.ui.components.SecondaryButton
import com.nvllz.notifsy.ui.components.animateReminderItem
import com.nvllz.notifsy.ui.components.rememberRelativeNow
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.AppPreferences

@Composable
fun ArchivedScreen(
    reminders: List<Reminder>,
    onBack: () -> Unit,
    onRestore: (Reminder) -> Unit,
    onDelete: (Reminder) -> Unit,
    onDeleteAll: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val now = rememberRelativeNow()
    val datePattern by remember { AppPreferences.dateFormatFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.dateFormat })
    val ordered = remember(reminders) {
        reminders.sortedWith(
            compareByDescending<Reminder> { it.archivedAt ?: it.updatedAt },
        )
    }
    val listState = rememberLazyListState()
    var overviewId by rememberSaveable { mutableStateOf<String?>(null) }
    val overview = overviewId?.let { id -> ordered.firstOrNull { it.id == id } }
    var overviewSnapshot by remember { mutableStateOf<Reminder?>(null) }
    val overviewState = remember { MutableTransitionState(false) }
    overviewState.targetState = overview != null
    LaunchedEffect(overview) {
        if (overview != null) overviewSnapshot = overview
    }
    LaunchedEffect(overviewState.isIdle, overviewState.currentState, overviewState.targetState) {
        if (overviewState.isIdle && !overviewState.currentState && !overviewState.targetState) {
            overviewSnapshot = null
            if (overview == null && overviewId != null) overviewId = null
        }
    }
    val shownOverview = overview ?: overviewSnapshot

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            ScreenHeader(
                stringResource(R.string.archived_title),
                onBack,
                Modifier.statusBarsPadding(),
            )
            Crossfade(
                targetState = ordered.isEmpty(),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                animationSpec = tween(200),
                label = "archived-content",
            ) { empty ->
                if (empty) {
                    Box(
                        Modifier.fillMaxSize().navigationBarsPadding().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.archived_empty),
                            fontSize = 15.sp,
                            color = NotifsyTheme.colors.accent,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize().navigationBarsPadding(),
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) {
                        itemsIndexed(ordered, key = { _, reminder -> reminder.id }) { index, reminder ->
                            ReminderGroupItem(
                                reminder = reminder,
                                now = { now.value },
                                datePattern = datePattern,
                                first = index == 0,
                                last = index == ordered.lastIndex,
                                onClick = { overviewId = reminder.id },
                                modifier = animateReminderItem(),
                            )
                        }
                        if (ordered.size > 1) {
                            item(key = "archived_delete_all") {
                                Column {
                                    Spacer(Modifier.height(16.dp))
                                    SecondaryButton(
                                        text = stringResource(R.string.delete_all_archived),
                                        onClick = onDeleteAll,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                        item(key = "archived_bottom") { Spacer(Modifier.height(24.dp)) }
                    }
                }
            }
        }

        shownOverview?.let { reminder ->
            ReminderOverviewDialog(
                reminder = reminder,
                now = { now.value },
                datePattern = datePattern,
                visibleState = overviewState,
                onEdit = null,
                onArchive = null,
                onDelete = {
                    overviewId = null
                    onDelete(reminder)
                },
                onDismiss = { overviewId = null },
                onRestore = {
                    overviewId = null
                    onRestore(reminder)
                },
            )
        }
    }
}
