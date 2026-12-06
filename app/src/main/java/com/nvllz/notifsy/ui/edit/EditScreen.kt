package com.nvllz.notifsy.ui.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nvllz.notifsy.R
import com.nvllz.notifsy.data.Reminder
import com.nvllz.notifsy.ui.components.ScreenHeader

@Composable
fun EditScreen(
    reminder: Reminder?,
    onBack: () -> Unit,
    onSave: (ReminderDraft) -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: (ReminderDraft) -> Unit,
) {
    if (reminder == null) {
        BackHandler(onBack = onBack)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                ScreenHeader(
                    stringResource(R.string.edit_title),
                    onBack,
                    Modifier.statusBarsPadding(),
                )
            }
        }
        return
    }

    key(reminder.id) {
        val canArchive = remember { !reminder.archived && !reminder.temporary }
        ReminderEditor(
            title = stringResource(R.string.edit_title),
            initialDraft = ReminderDraft.from(reminder),
            saveLabel = stringResource(R.string.action_save),
            autofocusTitle = false,
            onBack = onBack,
            onSave = onSave,
            onArchive = if (canArchive) onArchive else null,
            onDelete = onDelete,
            onDuplicate = onDuplicate,
        )
    }
}
