package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.TextOperations
import com.example.data.local.BackupSnapshotEntity
import com.example.data.model.DiffKind
import com.example.data.model.EditorTabState
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEditorPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiffViewerScreen(
    tabs: List<EditorTabState>,
    activeTab: EditorTabState,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val palette = LocalEditorPalette.current
    var compareTargetId by remember {
        mutableStateOf(tabs.firstOrNull { it.id != activeTab.id }?.id ?: "__SAVED__")
    }

    val leftText = if (compareTargetId == "__SAVED__") {
        activeTab.originalSavedText
    } else {
        tabs.firstOrNull { it.id == compareTargetId }?.value?.text ?: activeTab.originalSavedText
    }
    val leftLabel = if (compareTargetId == "__SAVED__") {
        "Last Saved (${activeTab.title})"
    } else {
        tabs.firstOrNull { it.id == compareTargetId }?.title ?: "Saved"
    }

    val diffLines = remember(leftText, activeTab.value.text) {
        TextOperations.computeLineDiff(leftText, activeTab.value.text)
    }
    val addedCount = remember(diffLines) { diffLines.count { it.kind == DiffKind.ADDED } }
    val removedCount = remember(diffLines) { diffLines.count { it.kind == DiffKind.REMOVED } }

    Surface(
        color = palette.background,
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to editor", tint = palette.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Compare / Diff", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text(
                        "$leftLabel  →  ${activeTab.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "+$addedCount  −$removedCount",
                    fontFamily = JetBrainsMono,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primary,
                    modifier = Modifier.padding(end = 12.dp),
                )
            }
            HorizontalDivider(color = palette.divider)

            // Compare source selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = compareTargetId == "__SAVED__",
                    onClick = { compareTargetId = "__SAVED__" },
                    label = { Text("Last Saved") },
                )
                tabs.filter { it.id != activeTab.id }.forEach { tab ->
                    FilterChip(
                        selected = compareTargetId == tab.id,
                        onClick = { compareTargetId = tab.id },
                        label = { Text(tab.title, maxLines = 1) },
                    )
                }
            }
            HorizontalDivider(color = palette.divider)

            if (addedCount == 0 && removedCount == 0) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No differences found", style = MaterialTheme.typography.titleMedium, color = palette.success)
                        Text("Both versions are identical.", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.editorBackground),
                ) {
                    items(diffLines) { line ->
                        val bg = when (line.kind) {
                            DiffKind.ADDED -> palette.diffAddedBg
                            DiffKind.REMOVED -> palette.diffRemovedBg
                            DiffKind.UNCHANGED -> palette.editorBackground
                        }
                        val fg = when (line.kind) {
                            DiffKind.ADDED -> palette.diffAddedText
                            DiffKind.REMOVED -> palette.diffRemovedText
                            DiffKind.UNCHANGED -> palette.textSecondary
                        }
                        val marker = when (line.kind) {
                            DiffKind.ADDED -> "+"
                            DiffKind.REMOVED -> "-"
                            DiffKind.UNCHANGED -> " "
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bg)
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = (line.leftLineNumber?.toString() ?: "").padStart(3),
                                fontFamily = JetBrainsMono,
                                fontSize = 10.5.sp,
                                color = palette.lineNumberText,
                                modifier = Modifier.width(32.dp),
                            )
                            Text(
                                text = (line.rightLineNumber?.toString() ?: "").padStart(3),
                                fontFamily = JetBrainsMono,
                                fontSize = 10.5.sp,
                                color = palette.lineNumberText,
                                modifier = Modifier.width(32.dp),
                            )
                            Text(
                                text = marker,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = fg,
                                modifier = Modifier.width(16.dp),
                            )
                            Text(
                                text = line.text.ifEmpty { " " },
                                fontFamily = JetBrainsMono,
                                fontSize = 12.sp,
                                color = fg,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupSnapshotsSheet(
    snapshots: List<BackupSnapshotEntity>,
    onCreateBackup: () -> Unit,
    onRestore: (BackupSnapshotEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Backup, contentDescription = null, tint = palette.primary)
                Spacer(Modifier.width(10.dp))
                Text("Backup Snapshots", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary, modifier = Modifier.weight(1f))
                Button(onClick = onCreateBackup) {
                    Text("Backup Now", fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            if (snapshots.isEmpty()) {
                Text(
                    "Auto-backups appear as you edit. Tap \"Backup Now\" to save a restore point immediately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    items(snapshots, key = { it.id }) { snap ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snap.fileTitle, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    "${snap.label} · ${fmt.format(Date(snap.createdAt))} · ${TextOperations.formatBytes(snap.byteSize.toLong())}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                )
                            }
                            IconButton(onClick = { onRestore(snap); onDismiss() }) {
                                Icon(Icons.Rounded.Restore, contentDescription = "Restore snapshot", tint = palette.primary)
                            }
                            IconButton(onClick = { onDelete(snap.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete snapshot", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                        HorizontalDivider(color = palette.divider.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}
