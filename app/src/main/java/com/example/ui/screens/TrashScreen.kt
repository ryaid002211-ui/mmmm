package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StoreRepository
import com.example.data.TRASH_SECTIONS
import com.example.data.TrashEntry
import com.example.data.TrashManager
import com.example.data.TrashSectionSpec
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.RedDanger

@Composable
fun TrashBinContent() {
    val store by StoreRepository.store.collectAsState()
    val grouped = remember(store.trashItems) {
        store.trashItems.groupBy { TrashManager.effectiveSection(it) }
    }

    var activeFilter by remember { mutableStateOf("all") }
    val expandedState = remember { mutableStateMapOf<String, Boolean>() }
    var confirmEmptyAll by remember { mutableStateOf(false) }
    var confirmEmptySection by remember { mutableStateOf<TrashSectionSpec?>(null) }
    var confirmDeleteOne by remember { mutableStateOf<TrashEntry?>(null) }

    val totalCount = store.trashItems.size
    val activeSectionsCount = TRASH_SECTIONS.count { !grouped[it.key].isNullOrEmpty() }
    val visibleSections = remember(activeFilter, grouped) {
        val base = if (activeFilter == "all") {
            TRASH_SECTIONS.filter { it.key != "other" || !grouped["other"].isNullOrEmpty() }
        } else {
            TRASH_SECTIONS.filter { it.key == activeFilter }
        }
        // Show non-empty sections first so users reach their deleted items immediately
        base.sortedByDescending { !grouped[it.key].isNullOrEmpty() }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header summary card + Empty All button
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("♻️", fontSize = 22.sp)
                        }
                        Column {
                            Text(
                                text = "سلة المحذوفات المفصلة",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.5.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (totalCount == 0) "السلة فارغة حالياً"
                                else "$totalCount عنصر محذوف في $activeSectionsCount قسم",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (totalCount > 0) {
                        FilledTonalButton(
                            onClick = { confirmEmptyAll = true },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = RedDanger.copy(alpha = 0.12f),
                                contentColor = RedDanger
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("trash_empty_all_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تفريغ الكل", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(
                    text = "كل صفحة لها قسم خاص داخل سلة المحذوفات يضم حساباتها أو صناديقها أو سنداتها المحذوفة مع إمكانية الاستعادة أو التفريغ النهائي.",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Section filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = activeFilter == "all",
                onClick = { activeFilter = "all" },
                label = { Text("الكل ($totalCount)", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            TRASH_SECTIONS.forEach { sec ->
                val count = grouped[sec.key]?.size ?: 0
                if (count > 0 || activeFilter == sec.key) {
                    FilterChip(
                        selected = activeFilter == sec.key,
                        onClick = { activeFilter = sec.key },
                        label = {
                            Text("${sec.icon} ${sec.label} ($count)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // Separate card per app page
        visibleSections.forEach { sec ->
            val items = grouped[sec.key].orEmpty()
            val hasItems = items.isNotEmpty()
            val expanded = expandedState[sec.key] ?: hasItems

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trash_section_${sec.key}"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (hasItems) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                ),
                shadowElevation = if (hasItems) 2.dp else 0.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Section Header Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { expandedState[sec.key] = !expanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (hasItems) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(sec.icon, fontSize = 18.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sec.label,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = if (hasItems) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (hasItems) "${items.size} عنصر محذوف" else "لا توجد محذوفات",
                                fontSize = 11.5.sp,
                                color = if (hasItems) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                fontWeight = if (hasItems) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                        if (hasItems) {
                            TextButton(
                                onClick = { confirmEmptySection = sec },
                                colors = ButtonDefaults.textButtonColors(contentColor = RedDanger),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("trash_empty_section_${sec.key}")
                            ) {
                                Text("تفريغ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (expanded) "طي القسم" else "عرض القسم",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = expanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            if (!hasItems) {
                                Text(
                                    text = "لا توجد عناصر محذوفة في قسم ${sec.label} حالياً.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                items.forEach { entry ->
                                    TrashEntryCard(
                                        entry = entry,
                                        onRestore = {
                                            val err = StoreRepository.restoreTrashItem(entry.id)
                                            StoreRepository.showToast(err ?: "تمت الاستعادة بنجاح إلى ${sec.label}")
                                        },
                                        onDeleteForever = { confirmDeleteOne = entry }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmEmptyAll) {
        AlertDialog(
            onDismissRequest = { confirmEmptyAll = false },
            title = { Text("تفريغ سلة المحذوفات بالكامل", fontWeight = FontWeight.ExtraBold) },
            text = { Text("سيتم حذف جميع العناصر ($totalCount) من كافة الأقسام نهائياً ولا يمكن التراجع. هل أنت متأكد؟") },
            confirmButton = {
                Button(
                    onClick = {
                        StoreRepository.emptyAllTrash()
                        confirmEmptyAll = false
                        StoreRepository.showToast("تم تفريغ سلة المحذوفات بالكامل")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) { Text("تفريغ الكل", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmptyAll = false }) { Text("إلغاء") }
            }
        )
    }

    confirmEmptySection?.let { sec ->
        val cnt = grouped[sec.key]?.size ?: 0
        AlertDialog(
            onDismissRequest = { confirmEmptySection = null },
            title = { Text("تفريغ قسم ${sec.label}", fontWeight = FontWeight.ExtraBold) },
            text = { Text("سيتم حذف ($cnt) عنصر من قسم ${sec.label} نهائياً. هل أنت متأكد؟") },
            confirmButton = {
                Button(
                    onClick = {
                        StoreRepository.emptyTrashSection(sec.key)
                        confirmEmptySection = null
                        StoreRepository.showToast("تم تفريغ قسم ${sec.label}")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) { Text("تفريغ القسم", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmptySection = null }) { Text("إلغاء") }
            }
        )
    }

    confirmDeleteOne?.let { entry ->
        AlertDialog(
            onDismissRequest = { confirmDeleteOne = null },
            title = { Text("حذف نهائي", fontWeight = FontWeight.ExtraBold) },
            text = { Text("هل تريد حذف \"${entry.title}\" نهائياً من سلة المحذوفات؟") },
            confirmButton = {
                Button(
                    onClick = {
                        StoreRepository.deleteTrashItemForever(entry.id)
                        confirmDeleteOne = null
                        StoreRepository.showToast("تم الحذف النهائي")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) { Text("حذف نهائي", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteOne = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun TrashEntryCard(
    entry: TrashEntry,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trash_entry_${entry.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = TrashManager.kindLabel(entry.kind),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        if (entry.date.isNotBlank()) {
                            Text(
                                text = entry.date,
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = entry.title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (entry.details.isNotBlank()) {
                        Text(
                            text = entry.details,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onRestore,
                    enabled = entry.payload.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GreenSuccess,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("trash_restore_${entry.id}")
                ) {
                    Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("استعادة", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
                OutlinedButton(
                    onClick = onDeleteForever,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RedDanger),
                    border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("trash_delete_forever_${entry.id}")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = "حذف نهائي", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("حذف نهائي", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
