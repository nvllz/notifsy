package com.nvllz.notifsy.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.Reminder
import com.nvllz.notifsy.ui.components.CircleIconButton
import com.nvllz.notifsy.ui.components.ReminderGroupItem
import com.nvllz.notifsy.ui.components.ReminderOverviewDialog
import com.nvllz.notifsy.ui.components.SectionLabel
import com.nvllz.notifsy.ui.components.animateReminderItem
import com.nvllz.notifsy.ui.components.rememberRelativeNow
import com.nvllz.notifsy.ui.theme.NotifsyTheme
import com.nvllz.notifsy.util.AppPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import kotlin.math.roundToInt

private val immediateComparator = Comparator<Reminder> { a, b ->
    val byCreated = a.createdAt.compareTo(b.createdAt)
    if (byCreated != 0) byCreated else a.title.compareTo(b.title, ignoreCase = true)
}
private val scheduledComparator = Comparator<Reminder> { a, b ->
    compareDateTimes(a.dueAt, b.dueAt)
}
private val repeatingComparator = Comparator<Reminder> { a, b ->
    compareDateTimes(a.dateTime, b.dateTime)
}
private const val SECTION_ANIMATION_MILLIS = 220

private const val BOTTOM_KEY = "home_bottom"

enum class HomeSection(val key: String) {
    Immediate("home_immediate"),
    Scheduled("home_scheduled"),
    Repeating("home_repeating"),
}

private sealed interface HomeHeaderContent {
    data object Title : HomeHeaderContent
    data class Selection(val count: Int) : HomeHeaderContent
}

private enum class HomeContent { Empty, Sections, Search, SearchEmpty }

private class SectionAnimation(expanded: Boolean, hiddenShown: Boolean) {
    val progress = Animatable(if (expanded) 1f else 0f)
    var running by mutableStateOf(false)
    val hiddenProgress = Animatable(if (hiddenShown) 1f else 0f)
    var hiddenRunning by mutableStateOf(false)
}

@Composable
fun HomeScreen(
    reminders: List<Reminder>,
    ready: Boolean,
    listState: LazyListState,
    collapsedSections: Set<String>,
    onToggleSection: (String) -> Unit,
    shownHiddenSections: Set<String>,
    onToggleHiddenSection: (String) -> Unit,
    onHiddenChange: (List<Reminder>, Boolean) -> Unit,
    fabShown: Boolean,
    onFabShownChange: (Boolean) -> Unit,
    searchActive: Boolean,
    searchQuery: String,
    searchListState: LazyListState,
    onSearchStart: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchClose: () -> Unit,
    onNew: () -> Unit,
    onArchived: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    showBackupWarning: Boolean,
    onOpenBackup: () -> Unit,
    onDismissBackupWarning: () -> Unit,
    showNotificationWarning: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpen: (String) -> Unit,
    onArchive: (Reminder) -> Unit,
    onDelete: (Reminder) -> Unit,
    onDone: (Reminder) -> Unit,
    onSnooze: (Reminder) -> Unit,
    onArchiveSelected: (List<Reminder>) -> Unit,
    onDeleteSelected: (List<Reminder>) -> Unit,
    overviewId: String?,
    onOverviewIdChange: (String?) -> Unit,
) {
    val overview = overviewId?.let { id -> reminders.firstOrNull { it.id == id } }
    var overviewSnapshot by remember { mutableStateOf<Reminder?>(null) }
    val overviewState = remember { MutableTransitionState(false) }
    overviewState.targetState = overview != null
    LaunchedEffect(overview) {
        if (overview != null) overviewSnapshot = overview
    }
    LaunchedEffect(overviewState.isIdle, overviewState.currentState, overviewState.targetState) {
        if (overviewState.isIdle && !overviewState.currentState && !overviewState.targetState) {
            overviewSnapshot = null
            if (overview == null && overviewId != null) onOverviewIdChange(null)
        }
    }
    val now = rememberRelativeNow()
    val datePattern by remember { AppPreferences.dateFormatFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { AppPreferences.dateFormat })
    val immediate = remember(reminders) {
        reminders.filter { it.dateTime == null && it.repetition == null }
            .sortedWith(immediateComparator)
    }
    val scheduled = remember(reminders) {
        reminders.filter { it.dateTime != null && it.repetition == null }
            .sortedWith(scheduledComparator)
    }
    val repeating = remember(reminders) {
        reminders.filter { it.repetition != null }
            .sortedWith(repeatingComparator)
    }
    val searching = searchActive && searchQuery.isNotBlank()
    val searchResults = remember(
        immediate,
        scheduled,
        repeating,
        searchQuery,
    ) {
        val term = searchQuery.trim()
        if (term.isEmpty()) {
            emptyList()
        } else {
            immediate.filter { it.matchesSearch(term) } +
                scheduled.filter { it.matchesSearch(term) } +
                repeating.filter { it.matchesSearch(term) }
        }
    }
    val isEmpty = immediate.isEmpty() && scheduled.isEmpty() && repeating.isEmpty()
    val shownOverview = overview ?: overviewSnapshot
    var fabLeaving by remember { mutableStateOf(false) }
    var selectedIds by rememberSaveable(
        stateSaver = listSaver(
            save = { it.toList() },
            restore = { it.toSet() },
        ),
    ) { mutableStateOf(emptySet<String>()) }
    var showSelectionActions by remember { mutableStateOf(false) }
    val selectionActive = selectedIds.isNotEmpty()
    val selectedReminders = reminders.filter { it.id in selectedIds }
    val canArchiveSelection = selectedReminders.none { it.temporary }
    val selectionAllHidden = selectedReminders.isNotEmpty() && selectedReminders.all { it.hidden }
    var lastCanArchive by remember { mutableStateOf(true) }
    LaunchedEffect(selectionActive, canArchiveSelection) {
        if (selectionActive) lastCanArchive = canArchiveSelection
    }
    val listBottomGap by animateDpAsState(
        targetValue = if (selectionActive) 80.dp else 26.dp,
        animationSpec = tween(220),
        label = "home-list-bottom-gap",
    )
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    fun toggleSelected(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun closeSearch() {
        focusManager.clearFocus()
        keyboard?.hide()
        onSearchClose()
    }

    fun openOverview(id: String) {
        if (searchActive) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
        onOverviewIdChange(id)
    }

    LaunchedEffect(selectionActive) {
        if (selectionActive) {
            delay(180)
            showSelectionActions = true
        } else {
            showSelectionActions = false
        }
    }

    LaunchedEffect(searchActive) {
        if (searchActive) selectedIds = emptySet()
    }

    LaunchedEffect(reminders) {
        val ids = reminders.mapTo(HashSet()) { it.id }
        if (!ids.containsAll(selectedIds)) {
            selectedIds = selectedIds.filter { it in ids }.toSet()
        }
    }

    BackHandler(enabled = selectionActive || searchActive) {
        if (selectionActive) {
            selectedIds = emptySet()
        } else {
            closeSearch()
        }
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isNotBlank()) searchListState.scrollToItem(0)
    }

    val animations = remember {
        HomeSection.entries.associateWith { section ->
            SectionAnimation(
                expanded = section.key !in collapsedSections,
                hiddenShown = section.key in shownHiddenSections,
            )
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.canScrollForward || listState.canScrollBackward }
            .collect { scrollable ->
                if (!scrollable) onFabShownChange(true)
            }
    }

    LaunchedEffect(listState) {
        var previousIndex = listState.firstVisibleItemIndex
        var previousOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { (index, offset) ->
            val delta = (index - previousIndex) * 10_000 + (offset - previousOffset)
            previousIndex = index
            previousOffset = offset
            if (!listState.isScrollInProgress) return@collect
            when {
                index == 0 && offset <= 0 -> onFabShownChange(true)
                delta > 4 -> onFabShownChange(false)
                delta < -4 -> onFabShownChange(true)
            }
        }
    }

    fun toggleSection(section: HomeSection) {
        val animation = animations.getValue(section)
        val collapsing = section.key !in collapsedSections
        val target = if (collapsing) 0f else 1f
        animation.running = true
        onToggleSection(section.key)
        scope.launch {
            animation.progress.animateTo(
                targetValue = target,
                animationSpec = tween(SECTION_ANIMATION_MILLIS, easing = FastOutSlowInEasing),
            )
            animation.running = false
        }
    }

    fun toggleHidden(section: HomeSection) {
        val animation = animations.getValue(section)
        val showing = section.key !in shownHiddenSections
        animation.hiddenRunning = true
        onToggleHiddenSection(section.key)
        scope.launch {
            animation.hiddenProgress.animateTo(
                targetValue = if (showing) 1f else 0f,
                animationSpec = tween(SECTION_ANIMATION_MILLIS, easing = FastOutSlowInEasing),
            )
            animation.hiddenRunning = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                HomeHeader(
                    onArchived = onArchived,
                    onSettings = onSettings,
                    onAbout = onAbout,
                    selectedCount = selectedIds.size,
                    selectionAllHidden = selectionAllHidden,
                    onToggleSelectionHidden = {
                        onHiddenChange(selectedReminders, !selectionAllHidden)
                        selectedIds = emptySet()
                    },
                    onClearSelection = { selectedIds = emptySet() },
                    searchActive = searchActive,
                    searchQuery = searchQuery,
                    onSearchStart = onSearchStart,
                    onSearchQueryChange = onSearchQueryChange,
                    onSearchClose = ::closeSearch,
                )
                AnimatedVisibility(
                    visible = showNotificationWarning,
                    enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                        fadeIn(tween(150)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                ) {
                    WarningCard(
                        icon = R.drawable.ic_notifications,
                        title = R.string.notification_warning_title,
                        body = R.string.notification_warning_body,
                        onOpen = onOpenNotificationSettings,
                        onDismiss = null,
                        modifier = Modifier.padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 8.dp,
                        ),
                    )
                }
                AnimatedVisibility(
                    visible = showBackupWarning,
                    enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                        fadeIn(tween(150)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                ) {
                    WarningCard(
                        icon = R.drawable.ic_backup,
                        title = R.string.backup_warning_title,
                        body = R.string.backup_warning_body,
                        onOpen = onOpenBackup,
                        onDismiss = onDismissBackupWarning,
                        modifier = Modifier.padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 8.dp,
                        ),
                    )
                }
                Box(
                    Modifier.weight(1f).fillMaxWidth().navigationBarsPadding().imePadding(),
                ) {
                    if (ready) {
                        val content = when {
                            searching && searchResults.isEmpty() -> HomeContent.SearchEmpty
                            searching -> HomeContent.Search
                            isEmpty -> HomeContent.Empty
                            else -> HomeContent.Sections
                        }
                        Crossfade(
                            targetState = content,
                            modifier = Modifier.fillMaxSize(),
                            animationSpec = tween(200),
                            label = "home-content",
                        ) { targetContent ->
                            when (targetContent) {
                                HomeContent.Empty -> EmptyState(
                                    R.string.home_empty_title,
                                    R.string.home_empty_body,
                                )

                                HomeContent.SearchEmpty -> EmptyState(
                                    R.string.search_empty_title,
                                    R.string.search_empty_body,
                                )

                                HomeContent.Search -> LazyColumn(
                                    Modifier.fillMaxSize(),
                                    state = searchListState,
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        top = 8.dp,
                                        end = 16.dp,
                                    ),
                                ) {
                                    itemsIndexed(
                                        searchResults,
                                        key = { _, reminder -> reminder.id },
                                    ) { index, reminder ->
                                        ReminderGroupItem(
                                            reminder = reminder,
                                            now = { now.value },
                                            datePattern = datePattern,
                                            first = index == 0,
                                            last = index == searchResults.lastIndex,
                                            onClick = {
                                                if (selectedIds.isNotEmpty()) {
                                                    toggleSelected(reminder.id)
                                                } else {
                                                    openOverview(reminder.id)
                                                }
                                            },
                                            modifier = animateReminderItem(),
                                            selected = reminder.id in selectedIds,
                                            onLongClick = { toggleSelected(reminder.id) },
                                        )
                                    }
                                    item(key = BOTTOM_KEY) { Spacer(Modifier.height(listBottomGap)) }
                                }

                                HomeContent.Sections -> LazyColumn(
                                    Modifier.fillMaxSize(),
                                    state = listState,
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                ) {
                                    reminderSection(
                                        HomeSection.Immediate,
                                        R.string.section_immediate,
                                        immediate,
                                        HomeSection.Immediate.key in collapsedSections,
                                        hiddenShown = HomeSection.Immediate.key in shownHiddenSections,
                                        selectionEnabled = true,
                                        animations = animations,
                                        now = { now.value },
                                        datePattern = datePattern,
                                        onToggle = { toggleSection(HomeSection.Immediate) },
                                        onToggleHidden = { toggleHidden(HomeSection.Immediate) },
                                        onOpen = ::openOverview,
                                        selectedIds = selectedIds,
                                        onToggleSelected = ::toggleSelected,
                                    )
                                    reminderSection(
                                        HomeSection.Scheduled,
                                        R.string.section_scheduled,
                                        scheduled,
                                        HomeSection.Scheduled.key in collapsedSections,
                                        hiddenShown = HomeSection.Scheduled.key in shownHiddenSections,
                                        selectionEnabled = true,
                                        animations = animations,
                                        now = { now.value },
                                        datePattern = datePattern,
                                        onToggle = { toggleSection(HomeSection.Scheduled) },
                                        onToggleHidden = { toggleHidden(HomeSection.Scheduled) },
                                        onOpen = ::openOverview,
                                        selectedIds = selectedIds,
                                        onToggleSelected = ::toggleSelected,
                                    )
                                    reminderSection(
                                        HomeSection.Repeating,
                                        R.string.section_repeating,
                                        repeating,
                                        HomeSection.Repeating.key in collapsedSections,
                                        hiddenShown = HomeSection.Repeating.key in shownHiddenSections,
                                        selectionEnabled = true,
                                        animations = animations,
                                        now = { now.value },
                                        datePattern = datePattern,
                                        onToggle = { toggleSection(HomeSection.Repeating) },
                                        onToggleHidden = { toggleHidden(HomeSection.Repeating) },
                                        onOpen = ::openOverview,
                                        selectedIds = selectedIds,
                                        onToggleSelected = ::toggleSelected,
                                    )
                                    item(key = BOTTOM_KEY) { Spacer(Modifier.height(listBottomGap)) }
                                }
                            }
                        }
                    }
                    if (!fabLeaving) {
                        NewFab(
                            visible = ready && fabShown && shownOverview == null &&
                                !selectionActive && !searchActive,
                            onClick = {
                                fabLeaving = true
                                onNew()
                            },
                            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                        )
                    }
                    SelectionActionBar(
                        visible = showSelectionActions && selectionActive,
                        archiveVisible = if (selectionActive) canArchiveSelection else lastCanArchive,
                        onArchive = {
                            val rows = selectedReminders
                            selectedIds = emptySet()
                            onArchiveSelected(rows)
                        },
                        onDelete = {
                            val rows = selectedReminders
                            selectedIds = emptySet()
                            onDeleteSelected(rows)
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                    )
                }
            }
        }

        shownOverview?.let { reminder ->
            val archiveAction: (() -> Unit)? = if (reminder.temporary) {
                null
            } else {
                {
                    onOverviewIdChange(null)
                    onArchive(reminder)
                }
            }
            ReminderOverviewDialog(
                reminder = reminder,
                now = { now.value },
                datePattern = datePattern,
                visibleState = overviewState,
                onEdit = { onOpen(reminder.id) },
                onArchive = archiveAction,
                onDelete = {
                    onOverviewIdChange(null)
                    onDelete(reminder)
                },
                onDone = {
                    onOverviewIdChange(null)
                    onDone(reminder)
                },
                onSnooze = {
                    onOverviewIdChange(null)
                    onSnooze(reminder)
                },
                onDismiss = { onOverviewIdChange(null) },
            )
        }
    }
}

@Composable
private fun WarningCard(
    icon: Int,
    title: Int,
    body: Int,
    onOpen: () -> Unit,
    onDismiss: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(NotifsyTheme.colors.muted)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(
                start = 16.dp,
                top = 12.dp,
                bottom = 12.dp,
                end = if (onDismiss != null) 4.dp else 16.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(title),
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(body),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                color = NotifsyTheme.colors.accent,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (onDismiss != null) {
            Spacer(Modifier.width(4.dp))
            CircleIconButton(onClick = onDismiss) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    stringResource(R.string.backup_warning_dismiss),
                    Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyState(title: Int, body: Int) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(title),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(body),
                fontSize = 14.sp,
                color = NotifsyTheme.colors.accent,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun LazyListScope.reminderSection(
    section: HomeSection,
    label: Int,
    rows: List<Reminder>,
    collapsed: Boolean,
    hiddenShown: Boolean,
    selectionEnabled: Boolean,
    animations: Map<HomeSection, SectionAnimation>,
    now: () -> LocalDateTime,
    datePattern: String,
    onToggle: () -> Unit,
    onToggleHidden: () -> Unit,
    onOpen: (String) -> Unit,
    selectedIds: Set<String>,
    onToggleSelected: (String) -> Unit,
) {
    if (rows.isEmpty()) return
    val animation = animations.getValue(section)
    val visibleRows = if (hiddenShown || animation.hiddenRunning) {
        rows
    } else {
        rows.filterNot { it.hidden }
    }
    val motionEnabled = animations.values.none { it.running || it.hiddenRunning }
    item(key = section.key + ":header", contentType = "header") {
        val headerModifier = if (motionEnabled) {
            Modifier.animateItem(
                fadeInSpec = null,
                placementSpec = tween(220, easing = FastOutSlowInEasing),
                fadeOutSpec = null,
            )
        } else {
            Modifier
        }
        SectionLabel(
            text = stringResource(label),
            count = if (collapsed) rows.size else null,
            expandable = true,
            expanded = !collapsed,
            hiddenCount = rows.count { it.hidden },
            hiddenShown = hiddenShown,
            onToggleHidden = onToggleHidden,
            onClick = onToggle,
            modifier = headerModifier,
        )
    }
    if (animation.running || !collapsed) {
        itemsIndexed(visibleRows, key = { _, reminder -> reminder.id }) { index, reminder ->
            ReminderGroupItem(
                reminder = reminder,
                now = now,
                datePattern = datePattern,
                first = index == 0,
                last = index == visibleRows.lastIndex,
                onClick = {
                    if (selectionEnabled && selectedIds.isNotEmpty()) {
                        onToggleSelected(reminder.id)
                    } else {
                        onOpen(reminder.id)
                    }
                },
                modifier = when {
                    reminder.hidden && (animation.running || animation.hiddenRunning) ->
                        Modifier.sectionContentHeight {
                            animation.progress.value * animation.hiddenProgress.value
                        }
                    animation.running -> Modifier.sectionContentHeight { animation.progress.value }
                    motionEnabled -> animateReminderItem(fadeIn = false)
                    else -> Modifier
                },
                selected = selectionEnabled && reminder.id in selectedIds,
                onLongClick = if (selectionEnabled) {
                    { onToggleSelected(reminder.id) }
                } else {
                    null
                },
            )
        }
    }
}

private fun Modifier.sectionContentHeight(
    progress: () -> Float,
): Modifier = clipToBounds()
    .layout { measurable, constraints ->
        val placeable = measurable.measure(
            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
        )
        val fraction = progress().coerceIn(0f, 1f)
        val height = (placeable.height * fraction).roundToInt()
            .coerceIn(0, placeable.height)
        layout(placeable.width, height) {
            placeable.place(0, 0)
        }
    }

private fun compareDateTimes(a: LocalDateTime?, b: LocalDateTime?): Int = when {
    a == null && b == null -> 0
    a == null -> 1
    b == null -> -1
    else -> when {
        a.isBefore(b) -> -1
        a.isAfter(b) -> 1
        else -> 0
    }
}

private fun Reminder.matchesSearch(term: String): Boolean =
    title.contains(term, ignoreCase = true) || body.contains(term, ignoreCase = true)

@Composable
private fun HomeHeader(
    onArchived: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    selectedCount: Int,
    selectionAllHidden: Boolean,
    onToggleSelectionHidden: () -> Unit,
    onClearSelection: () -> Unit,
    searchActive: Boolean,
    searchQuery: String,
    onSearchStart: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchClose: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val content = if (selectedCount > 0) {
        HomeHeaderContent.Selection(selectedCount)
    } else {
        HomeHeaderContent.Title
    }
    Row(
        Modifier.fillMaxWidth().statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = searchActive,
            transitionSpec = {
                fadeIn(tween(160, delayMillis = 40)) togetherWith fadeOut(tween(120))
            },
            modifier = Modifier.weight(1f),
            label = "home-header",
        ) { searching ->
            if (searching) {
                SearchHeader(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onClose = onSearchClose,
                )
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedContent(
                        targetState = content,
                        transitionSpec = {
                            fadeIn(tween(160, delayMillis = 40)) togetherWith fadeOut(tween(120))
                        },
                        modifier = Modifier.weight(1f),
                        label = "home-header-title",
                    ) { targetContent ->
                        when (targetContent) {
                            is HomeHeaderContent.Selection -> Row(
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onClearSelection,
                                ).padding(start = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_chevron_right),
                                    stringResource(R.string.selection_clear),
                                    Modifier.size(20.dp).rotate(180f),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    pluralStringResource(
                                        R.plurals.selection_count,
                                        targetContent.count,
                                        targetContent.count,
                                    ),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            HomeHeaderContent.Title -> Text(
                                stringResource(R.string.app_name),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                    }
                    if (selectedCount == 0) {
                        CircleIconButton(
                            onClick = {
                                menuOpen = false
                                onSearchStart()
                            },
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_search),
                                stringResource(R.string.search_open),
                                Modifier.size(24.dp),
                            )
                        }
                        Box {
                            CircleIconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    painterResource(R.drawable.ic_overflow),
                                    stringResource(R.string.more_options),
                                    Modifier.size(24.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                containerColor = NotifsyTheme.colors.dialogSurface,
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.archived_title),
                                            fontSize = 16.sp,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            painterResource(R.drawable.ic_archive),
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        onArchived()
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.settings_title),
                                            fontSize = 16.sp,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            painterResource(R.drawable.ic_settings),
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        onSettings()
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.about_title),
                                            fontSize = 16.sp,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            painterResource(R.drawable.ic_info),
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        onAbout()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (selectedCount > 0) {
            CircleIconButton(onClick = onToggleSelectionHidden) {
                Crossfade(
                    targetState = selectionAllHidden,
                    animationSpec = tween(150),
                    label = "selection_hide_icon",
                ) { allHidden ->
                    Icon(
                        painterResource(
                            if (allHidden) R.drawable.ic_eye else R.drawable.ic_eye_off,
                        ),
                        stringResource(
                            if (allHidden) R.string.action_unhide else R.string.action_hide,
                        ),
                        Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        if (query.isEmpty()) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(onClick = onClose) {
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                stringResource(R.string.search_close),
                Modifier.size(24.dp).rotate(180f),
            )
        }
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).padding(start = 8.dp).focusRequester(focusRequester),
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            decorationBox = { innerTextField ->
                Box(
                    Modifier.fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(NotifsyTheme.colors.muted)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            stringResource(R.string.search_hint),
                            fontSize = 16.sp,
                            color = NotifsyTheme.colors.accent,
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}

@Composable
private fun NewFab(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = scaleIn(initialScale = 0.5f) + fadeIn(),
        exit = scaleOut(targetScale = 0.5f) + fadeOut(),
    ) {
        ExtendedFloatingActionButton(
            onClick = onClick,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.onSurface,
            contentColor = NotifsyTheme.colors.background,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp,
                focusedElevation = 0.dp,
                hoveredElevation = 0.dp,
            ),
            icon = {
                Icon(
                    painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            },
            text = {
                Text(
                    stringResource(R.string.action_new),
                    fontWeight = FontWeight.SemiBold,
                )
            },
        )
    }
}

@Composable
private fun SelectionActionBar(
    visible: Boolean,
    archiveVisible: Boolean,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(tween(260)) { it } + fadeIn(tween(200)),
        exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140)),
    ) {
        Row(
            Modifier.clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface)
                .padding(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = archiveVisible,
                enter = expandHorizontally(tween(220)) + fadeIn(tween(200)),
                exit = shrinkHorizontally(tween(180)) + fadeOut(tween(140)),
            ) {
                SelectionActionButton(
                    icon = R.drawable.ic_archive,
                    label = stringResource(R.string.action_archive),
                    onClick = onArchive,
                )
            }
            SelectionActionButton(
                icon = R.drawable.ic_delete,
                label = stringResource(R.string.action_delete),
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun SelectionActionButton(icon: Int, label: String, onClick: () -> Unit) {
    val contentColor = NotifsyTheme.colors.background
    Row(
        Modifier.clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            color = contentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
