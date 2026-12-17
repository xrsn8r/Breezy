package dev.breezy.browser.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import dev.breezy.browser.browser.TabManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.breezy.browser.AppSettings
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.breezy.browser.browser.BrowserTab
import dev.breezy.browser.browser.UrlInput

// --- Tabs ------------------------------------------------------------------------------------

/** Tab group colours (index stored with the group): readable on dark and light sheets. */
val TabGroupColors = listOf(
    "Blue" to Color(0xFF7EA6F7), "Green" to Color(0xFF6DD58C), "Yellow" to Color(0xFFF2C94C),
    "Red" to Color(0xFFF28B82), "Purple" to Color(0xFFC58AF9), "Pink" to Color(0xFFFF8BCB),
    "Cyan" to Color(0xFF78D9EC), "Orange" to Color(0xFFFCAD70),
)

fun groupColor(index: Int): Color = TabGroupColors[index.mod(TabGroupColors.size)].second

/** What the tab switcher can do with groups (all no-ops by default, e.g. in previews). */
class TabGroupActions(
    val onMove: (BrowserTab, Long?) -> Unit = { _, _ -> },
    val onCreate: (name: String, color: Int, tab: BrowserTab?) -> Unit = { _, _, _ -> },
    val onUpdate: (TabManager.TabGroup) -> Unit = {},
    val onUngroup: (Long) -> Unit = {},
    val onCloseGroup: (Long) -> Unit = {},
    /** A tab was dragged onto another one. */
    val onDropOnto: (dragged: BrowserTab, target: BrowserTab) -> Unit = { _, _ -> },
)

@Composable
fun TabsSheet(
    hazeState: dev.chrisbanes.haze.HazeState? = null,
    tabs: List<BrowserTab>,
    current: BrowserTab?,
    onSelect: (BrowserTab) -> Unit,
    onClose: (BrowserTab) -> Unit,
    onNewTab: (groupId: Long?) -> Unit,
    onNewPrivateTab: () -> Unit,
    onDismiss: () -> Unit,
    groups: List<TabManager.TabGroup> = emptyList(),
    actions: TabGroupActions = TabGroupActions(),
) {
    // Groups with at least one open tab (a group whose last tab is waiting for Undo is hidden).
    val visibleGroups = groups.filter { g -> tabs.any { it.groupId == g.id } }
    var filter by remember { mutableStateOf<Long?>(null) }
    val shownGroup = visibleGroups.firstOrNull { it.id == filter }
    val shown = if (shownGroup == null) tabs else tabs.filter { it.groupId == shownGroup.id }
    var menuFor by remember { mutableStateOf<BrowserTab?>(null) }
    var editing by remember { mutableStateOf<GroupEdit?>(null) }

    // Drag a tab onto another to group them. Hold to pick it up; let go without moving for the menu.
    val cardBounds = remember { androidx.compose.runtime.mutableStateMapOf<Long, androidx.compose.ui.geometry.Rect>() }
    var dragging by remember { mutableStateOf<BrowserTab?>(null) }
    var dragOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) } // finger, in root coords, at pickup
    var dragOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val currentShown by androidx.compose.runtime.rememberUpdatedState(shown)
    val currentActions by androidx.compose.runtime.rememberUpdatedState(actions)
    // Read fresh from state each time (the gesture handlers outlive recompositions).
    fun targetNow(): BrowserTab? = dragging?.let { d ->
        val finger = dragOrigin + dragOffset
        currentShown.firstOrNull { it !== d && cardBounds[it.id]?.contains(finger) == true }
    }
    val dropTarget = targetNow()
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    androidx.compose.runtime.LaunchedEffect(dropTarget) {
        if (dropTarget != null) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
    }

    BreezySheet(hazeState, onDismissRequest = onDismiss) {
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (shownGroup == null) "${tabs.size} tabs" else "${shownGroup.name} · ${shown.size}",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (shownGroup != null) {
                IconButton(onClick = { editing = GroupEdit(group = shownGroup) }) { Icon(Icons.Rounded.Edit, "Edit group") }
            } else if (BrowserTab.multiProfileSupported) {
                IconButton(onClick = onNewPrivateTab) { Icon(Icons.Rounded.VisibilityOff, "New private tab") }
            }
            FilledTonalButton(onClick = { onNewTab(shownGroup?.id) }) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("New tab")
            }
        }
        if (visibleGroups.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                item(key = "all") {
                    FilterChip(
                        selected = shownGroup == null,
                        onClick = { filter = null },
                        label = { Text("All") },
                        modifier = Modifier.animateItem(),
                    )
                }
                items(visibleGroups, key = { it.id }) { g ->
                    FilterChip(
                        selected = shownGroup?.id == g.id,
                        onClick = { filter = if (shownGroup?.id == g.id) null else g.id },
                        label = { Text("${g.name} · ${tabs.count { it.groupId == g.id }}", maxLines = 1) },
                        leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(groupColor(g.color))) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        } else if (tabs.size > 1) {
            Text(
                "Drag a tab onto another to group them",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, top = 4.dp),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(shown, key = { it.id }) { t ->
                val selected = t === current
                val corner by animateFloatAsState(if (selected) 32f else 20f, label = "corner")
                val shape = RoundedCornerShape(corner.dp)
                val group = groups.firstOrNull { it.id == t.groupId }
                // Swipe sideways to close (Settings → Search & browsing); the card fades as it goes.
                val dismiss = androidx.compose.material3.rememberSwipeToDismissBoxState(positionalThreshold = { it * 0.35f })
                androidx.compose.material3.SwipeToDismissBox(
                    state = dismiss,
                    backgroundContent = {},
                    enableDismissFromStartToEnd = AppSettings.swipeToCloseTabs,
                    enableDismissFromEndToStart = AppSettings.swipeToCloseTabs,
                    onDismiss = { onClose(t) },
                    // Cards slide into place as tabs open, close or move between groups.
                    modifier = Modifier
                        // Same modifiers whether or not it's being dragged: swapping them mid-gesture
                        // would reset the touch handling and cancel the drag.
                        .zIndex(if (dragging === t) 1f else 0f)
                        .animateItem(placementSpec = if (dragging === t) null else androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(
                            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                        ))
                        .graphicsLayer {
                        if (dragging === t) {
                            translationX = dragOffset.x; translationY = dragOffset.y
                            scaleX = 1.05f; scaleY = 1.05f
                            shadowElevation = 16.dp.toPx(); this.shape = shape; clip = true
                        } else if (dropTarget === t) {
                            scaleX = 0.94f; scaleY = 0.94f
                        }
                        val f = (1f - kotlin.math.abs(runCatching { dismiss.requireOffset() }.getOrDefault(0f)) / (size.width.coerceAtLeast(1f))).coerceIn(0f, 1f)
                        alpha = 0.3f + 0.7f * f
                    },
                ) {
                    Card(
                        shape = shape,
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) frostedFill(MaterialTheme.colorScheme.primaryContainer, tint = MaterialTheme.colorScheme.primaryContainer)
                            else frostedFill(MaterialTheme.colorScheme.surfaceContainerHigh),
                        ),
                        // In "All", a grouped tab wears its group's colour; a drop target gets a highlight.
                        border = when {
                            dropTarget === t -> BorderStroke(3.dp, group?.let { groupColor(it.color) } ?: MaterialTheme.colorScheme.primary)
                            group != null && shownGroup == null -> BorderStroke(2.dp, groupColor(group.color))
                            else -> null
                        },
                        modifier = Modifier
                            .height(120.dp)
                            .onGloballyPositioned { if (dragging !== t) cardBounds[t.id] = it.boundsInRoot() }
                            .clip(shape)
                            .clickable {
                                if (dragging == null) onSelect(t)
                            }
                            // Screen readers get the group menu as an action (touch uses hold above).
                            .semantics {
                                customActions = listOf(CustomAccessibilityAction("Group tab") { menuFor = t; true })
                            }
                            // Inside the click handler so it sees the finger first: after a hold it
                            // claims the release, so the hold doesn't also count as a tap.
                            .pointerInput(t) {
                                var moved = false
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { at ->
                                        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                        dragOrigin = (cardBounds[t.id]?.topLeft ?: androidx.compose.ui.geometry.Offset.Zero) + at
                                        dragOffset = androidx.compose.ui.geometry.Offset.Zero
                                        moved = false
                                        dragging = t
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffset += amount
                                        if (dragOffset.getDistance() > viewConfiguration.touchSlop) moved = true
                                    },
                                    onDragEnd = {
                                        val target = targetNow()
                                        dragging = null
                                        when {
                                            target != null -> currentActions.onDropOnto(t, target)
                                            !moved -> menuFor = t // held without dragging: the group menu
                                        }
                                        dragOffset = androidx.compose.ui.geometry.Offset.Zero
                                    },
                                    onDragCancel = {
                                        dragging = null
                                        dragOffset = androidx.compose.ui.geometry.Offset.Zero
                                    },
                                )
                            },

                    ) {
                        Column(Modifier.padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (t.isPrivate) Icon(Icons.Rounded.VisibilityOff, "Private", Modifier.size(20.dp))
                                else Favicon(t, 20)
                                Spacer(Modifier.weight(1f))
                                IconButton(onClick = { onClose(t) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close tab")
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                t.title.ifEmpty { "New tab" },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                UrlInput.display(t.url),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    menuFor?.let { t ->
        GroupPicker(
            tab = t,
            groups = groups,
            onPick = { id -> actions.onMove(t, id); menuFor = null },
            onNewGroup = { menuFor = null; editing = GroupEdit(tab = t, color = groups.size) },
            onDismiss = { menuFor = null },
        )
    }
    editing?.let { e ->
        GroupEditor(
            edit = e,
            onSave = { name, color ->
                if (e.group == null) actions.onCreate(name, color, e.tab)
                else actions.onUpdate(e.group.copy(name = name, color = color))
                editing = null
            },
            onUngroup = e.group?.let { g -> { actions.onUngroup(g.id); filter = null; editing = null } },
            onCloseTabs = e.group?.let { g -> { actions.onCloseGroup(g.id); filter = null; editing = null } },
            onDismiss = { editing = null },
        )
    }
}

/** A group being created (for [tab], if any) or edited ([group]). */
private data class GroupEdit(
    val group: TabManager.TabGroup? = null,
    val tab: BrowserTab? = null,
    val color: Int = group?.color ?: 0,
)

@Composable
private fun GroupPicker(
    tab: BrowserTab,
    groups: List<TabManager.TabGroup>,
    onPick: (Long?) -> Unit,
    onNewGroup: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (tab.groupId == null) "Add to group" else "Move to group") },
        text = {
            Column {
                groups.filter { it.id != tab.groupId }.forEach { g ->
                    ListItem(
                        leadingContent = { Box(Modifier.size(14.dp).clip(CircleShape).background(groupColor(g.color))) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onPick(g.id) },
                    ) { Text(g.name) }
                }
                ListItem(
                    leadingContent = { Icon(Icons.Rounded.Add, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onNewGroup),
                ) { Text("New group…") }
                if (tab.groupId != null) {
                    ListItem(
                        leadingContent = { Icon(Icons.Rounded.Close, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onPick(null) },
                    ) { Text("Remove from group") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun GroupEditor(
    edit: GroupEdit,
    onSave: (name: String, color: Int) -> Unit,
    onUngroup: (() -> Unit)?,
    onCloseTabs: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(edit.group?.name ?: "") }
    var color by remember { mutableStateOf(edit.color.mod(TabGroupColors.size)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (edit.group == null) "New group" else "Edit group") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    singleLine = true,
                    placeholder = { Text("Name, e.g. Shopping") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                // Colour swatches, two rows of four.
                TabGroupColors.indices.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { i ->
                            val (label, c) = TabGroupColors[i]
                            Box(
                                Modifier
                                    .padding(6.dp)
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .then(if (i == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                    .clickable(onClickLabel = label) { color = i },
                            )
                        }
                    }
                }
                if (onUngroup != null && onCloseTabs != null) {
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = onUngroup) { Text("Ungroup (keep tabs open)") }
                    TextButton(onClick = onCloseTabs) { Text("Close all tabs in group", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.ifBlank { TabGroupColors[color].first }, color) }) {
                Text(if (edit.group == null) "Create" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
