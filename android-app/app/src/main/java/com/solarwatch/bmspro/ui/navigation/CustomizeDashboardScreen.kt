package com.solarwatch.bmspro.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.solarwatch.bmspro.ui.theme.GigaPowerPalette
import com.solarwatch.bmspro.ui.theme.LocalGigaPowerPalette
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private data class DropTarget(
    val location: DashboardNavLocation,
    val index: Int
)

/**
 * Dedicated "Customize Dashboard" screen allowing users to drag and drop sections
 * between Bottom Navigation (Area A) and More Menu (Area B), reorder inside each area,
 * hide/unhide eligible sections, preview the resulting bottom bar live, and reset to defaults.
 *
 * Uses pure native Jetpack Compose gestures (`detectDragGestures` / `detectDragGesturesAfterLongPress`)
 * with zero external drag-and-drop dependencies.
 */
@Composable
fun CustomizeDashboardScreen(
    controller: NavigationLayoutController,
    iconForSection: (String) -> ImageVector,
    onBack: () -> Unit,
    onOpenSection: (String) -> Unit
) {
    val p = LocalGigaPowerPalette.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    val config = controller.config
    val hiddenIds = remember(config) { DashboardNavigationPolicy.hiddenSectionIds(config) }
    val visibleBottomIds = remember(config) { DashboardNavigationPolicy.visibleBottomBarIds(config) }
    val statusMessage = controller.statusMessage

    var showResetDialog by remember { mutableStateOf(false) }

    // Cross-area drag state
    var rootOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    var rootHeightPx by remember { mutableFloatStateOf(0f) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var draggingSourceLocation by remember { mutableStateOf<DashboardNavLocation?>(null) }
    var pointerRootY by remember { mutableFloatStateOf(0f) }
    var pointerRootX by remember { mutableFloatStateOf(0f) }
    var dragGrabOffsetY by remember { mutableFloatStateOf(0f) }
    var hoveredTarget by remember { mutableStateOf<DropTarget?>(null) }

    val itemBounds = remember { mutableStateMapOf<String, Rect>() }
    var bottomZoneBounds by remember { mutableStateOf<Rect?>(null) }
    var moreZoneBounds by remember { mutableStateOf<Rect?>(null) }

    fun computeDropTarget(curPointerY: Float): DropTarget? {
        val bRect = bottomZoneBounds
        val mRect = moreZoneBounds

        val targetLoc = when {
            bRect != null && curPointerY in bRect.top..bRect.bottom -> DashboardNavLocation.BOTTOM_BAR
            mRect != null && curPointerY in mRect.top..mRect.bottom -> DashboardNavLocation.MORE_MENU
            bRect != null && mRect != null -> {
                val distBottom = kotlin.math.abs(curPointerY - bRect.center.y)
                val distMore = kotlin.math.abs(curPointerY - mRect.center.y)
                if (distBottom <= distMore) DashboardNavLocation.BOTTOM_BAR else DashboardNavLocation.MORE_MENU
            }
            bRect != null -> DashboardNavLocation.BOTTOM_BAR
            mRect != null -> DashboardNavLocation.MORE_MENU
            else -> return null
        }

        val list = if (targetLoc == DashboardNavLocation.BOTTOM_BAR) {
            config.bottomBarIds
        } else {
            config.moreMenuIds
        }
        var index = list.size
        for (i in list.indices) {
            val rect = itemBounds[list[i]] ?: continue
            if (curPointerY < rect.center.y) {
                index = i
                break
            }
        }
        return DropTarget(location = targetLoc, index = index)
    }

    fun startDrag(sectionId: String, sourceLocation: DashboardNavLocation, localOffset: Offset) {
        val rect = itemBounds[sectionId]
        val startRootY = if (rect != null) rect.top + localOffset.y else rootOriginInWindow.y
        val startRootX = if (rect != null) rect.left + localOffset.x else rootOriginInWindow.x
        draggingId = sectionId
        draggingSourceLocation = sourceLocation
        dragGrabOffsetY = if (rect != null) (startRootY - rect.top).coerceIn(0f, rect.height) else with(density) { 28.dp.toPx() }
        pointerRootY = startRootY
        pointerRootX = startRootX
        hoveredTarget = computeDropTarget(startRootY)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun updateDrag(delta: Offset) {
        pointerRootY += delta.y
        pointerRootX += delta.x
        hoveredTarget = computeDropTarget(pointerRootY)
    }

    fun finishDrag() {
        val activeId = draggingId
        val target = hoveredTarget
        if (activeId != null && target != null) {
            controller.moveSection(activeId, target.location, target.index)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        draggingId = null
        draggingSourceLocation = null
        hoveredTarget = null
    }

    fun cancelDrag() {
        draggingId = null
        draggingSourceLocation = null
        hoveredTarget = null
    }

    // Smooth edge auto-scroll when dragging near the top or bottom of the viewport.
    LaunchedEffect(draggingId != null) {
        val edgeThresholdPx = with(density) { 84.dp.toPx() }
        val stepPx = with(density) { 14.dp.toPx() }
        while (draggingId != null) {
            val localY = pointerRootY - rootOriginInWindow.y
            when {
                localY < edgeThresholdPx && scrollState.canScrollBackward -> {
                    scrollState.scrollBy(-stepPx)
                    hoveredTarget = computeDropTarget(pointerRootY)
                }
                rootHeightPx > 0f && localY > (rootHeightPx - edgeThresholdPx) && scrollState.canScrollForward -> {
                    scrollState.scrollBy(stepPx)
                    hoveredTarget = computeDropTarget(pointerRootY)
                }
            }
            delay(16L)
        }
    }

    // Auto-clear transient status banner after 4 seconds.
    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(4_000L)
            controller.dismissStatus()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.canvas)
            .onGloballyPositioned { coords ->
                rootOriginInWindow = coords.boundsInRoot().topLeft
                rootHeightPx = coords.size.height.toFloat()
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState, enabled = draggingId == null)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(p.inset)
                                .border(1.dp, p.border, RoundedCornerShape(11.dp))
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = p.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = p.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Customize Dashboard",
                                    color = p.textPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "Drag handles to move or reorder · saved locally offline",
                                color = p.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Compact summary pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NavSummaryMetric(
                            modifier = Modifier.weight(1f),
                            label = "BOTTOM BAR",
                            value = "${config.bottomBarIds.size}/${NavigationRegistry.MAX_MOVABLE_BOTTOM_ITEMS} + More",
                            accent = p.accent,
                            palette = p
                        )
                        NavSummaryMetric(
                            modifier = Modifier.weight(1f),
                            label = "MORE MENU",
                            value = "${config.moreMenuIds.size} items",
                            accent = p.positive,
                            palette = p
                        )
                        NavSummaryMetric(
                            modifier = Modifier.weight(1f),
                            label = "HIDDEN",
                            value = "${hiddenIds.size}",
                            accent = if (hiddenIds.isNotEmpty()) p.warning else p.textMuted,
                            palette = p
                        )
                    }
                }
            }

            // Transient Feedback Banner
            AnimatedVisibility(
                visible = !statusMessage.isNullOrBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = p.surface,
                    border = BorderStroke(1.dp, p.accent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = p.positive,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = statusMessage.orEmpty(),
                            color = p.textPrimary,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = p.textMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { controller.dismissStatus() }
                        )
                    }
                }
            }

            // Live Bottom Navigation Preview
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = p.inset),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "LIVE BOTTOM BAR PREVIEW",
                        color = p.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.8.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.surface)
                            .border(1.dp, p.border.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        visibleBottomIds.forEach { id ->
                            val def = NavigationRegistry.requireById(id)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenSection(id) }
                                    .padding(horizontal = 2.dp)
                            ) {
                                Icon(
                                    imageVector = iconForSection(id),
                                    contentDescription = def.fullTitle,
                                    tint = p.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = def.shortLabel,
                                    color = p.textPrimary,
                                    fontSize = 8.5.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "More",
                                tint = p.positive,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "More",
                                color = p.positive,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Quick Recovery Strip for Hidden Sections
            AnimatedVisibility(
                visible = hiddenIds.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = p.surface),
                    border = BorderStroke(1.dp, p.warning.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = p.warning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Hidden Sections (${hiddenIds.size})",
                                color = p.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "· Tap to restore",
                                color = p.textMuted,
                                fontSize = 11.sp
                            )
                        }
                        hiddenIds.forEach { id ->
                            val def = NavigationRegistry.requireById(id)
                            val loc = DashboardNavigationPolicy.locationOf(config, id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p.inset)
                                    .border(1.dp, p.border, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = iconForSection(id),
                                    contentDescription = null,
                                    tint = p.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = def.fullTitle,
                                        color = p.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = "Assigned to ${loc?.label ?: "More Menu"}",
                                        color = p.textMuted,
                                        fontSize = 10.sp
                                    )
                                }
                                TextButton(
                                    onClick = { controller.setVisibility(id, visible = true) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = p.positive,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Restore",
                                        color = p.positive,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // AREA A — BOTTOM NAVIGATION
            val isHoveringBottom = draggingId != null && hoveredTarget?.location == DashboardNavLocation.BOTTOM_BAR
            val bottomBorderColor by animateColorAsState(
                targetValue = if (isHoveringBottom) p.accent else p.border,
                animationSpec = tween(160),
                label = "bottomAreaBorder"
            )
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(if (isHoveringBottom) 1.5.dp else 1.dp, bottomBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { bottomZoneBounds = it.boundsInRoot() }
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AreaHeaderRow(
                        areaTag = "AREA A",
                        title = "Bottom Navigation",
                        subtitle = "${config.bottomBarIds.size} of ${NavigationRegistry.MAX_MOVABLE_BOTTOM_ITEMS} movable slots · More is anchored",
                        accent = p.accent,
                        isDropActive = isHoveringBottom,
                        palette = p
                    )

                    config.bottomBarIds.forEachIndexed { idx, id ->
                        if (isHoveringBottom && hoveredTarget?.index == idx) {
                            DropInsertionLine(accent = p.accent)
                        }
                        val def = NavigationRegistry.requireById(id)
                        val isDraggingThis = draggingId == id
                        val isHidden = id in config.hiddenIds
                        DraggableSectionRow(
                            definition = def,
                            icon = iconForSection(id),
                            location = DashboardNavLocation.BOTTOM_BAR,
                            isDragging = isDraggingThis,
                            isHidden = isHidden,
                            canMoveToOtherArea = config.bottomBarIds.size > NavigationRegistry.MIN_MOVABLE_BOTTOM_ITEMS,
                            palette = p,
                            onPositioned = { rect -> itemBounds[id] = rect },
                            onStartDrag = { offset -> startDrag(id, DashboardNavLocation.BOTTOM_BAR, offset) },
                            onDragDelta = ::updateDrag,
                            onEndDrag = ::finishDrag,
                            onCancelDrag = ::cancelDrag,
                            onMoveArea = { controller.moveToMore(id) },
                            onToggleVisibility = { controller.toggleVisibility(id) },
                            onOpen = { onOpenSection(id) }
                        )
                    }

                    if (isHoveringBottom && hoveredTarget?.index == config.bottomBarIds.size) {
                        DropInsertionLine(accent = p.accent)
                    }

                    // Locked "More" anchor row so user clearly sees More always remains accessible.
                    LockedMoreAnchorRow(palette = p)
                }
            }

            // AREA B — MORE MENU
            val isHoveringMore = draggingId != null && hoveredTarget?.location == DashboardNavLocation.MORE_MENU
            val moreBorderColor by animateColorAsState(
                targetValue = if (isHoveringMore) p.positive else p.border,
                animationSpec = tween(160),
                label = "moreAreaBorder"
            )
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = p.surface),
                border = BorderStroke(if (isHoveringMore) 1.5.dp else 1.dp, moreBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { moreZoneBounds = it.boundsInRoot() }
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AreaHeaderRow(
                        areaTag = "AREA B",
                        title = "More Menu",
                        subtitle = "Drag sections up to Bottom Navigation or reorder here",
                        accent = p.positive,
                        isDropActive = isHoveringMore,
                        palette = p
                    )

                    if (config.moreMenuIds.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(p.inset)
                                .border(
                                    1.dp,
                                    if (isHoveringMore) p.positive else p.border,
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Drop any section here to move it into More",
                                color = if (isHoveringMore) p.positive else p.textMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else {
                        config.moreMenuIds.forEachIndexed { idx, id ->
                            if (isHoveringMore && hoveredTarget?.index == idx) {
                                DropInsertionLine(accent = p.positive)
                            }
                            val def = NavigationRegistry.requireById(id)
                            val isDraggingThis = draggingId == id
                            val isHidden = id in config.hiddenIds
                            DraggableSectionRow(
                                definition = def,
                                icon = iconForSection(id),
                                location = DashboardNavLocation.MORE_MENU,
                                isDragging = isDraggingThis,
                                isHidden = isHidden,
                                canMoveToOtherArea = config.bottomBarIds.size < NavigationRegistry.MAX_MOVABLE_BOTTOM_ITEMS,
                                palette = p,
                                onPositioned = { rect -> itemBounds[id] = rect },
                                onStartDrag = { offset -> startDrag(id, DashboardNavLocation.MORE_MENU, offset) },
                                onDragDelta = ::updateDrag,
                                onEndDrag = ::finishDrag,
                                onCancelDrag = ::cancelDrag,
                                onMoveArea = { controller.moveToBottom(id) },
                                onToggleVisibility = { controller.toggleVisibility(id) },
                                onOpen = { onOpenSection(id) }
                            )
                        }

                        if (isHoveringMore && hoveredTarget?.index == config.moreMenuIds.size) {
                            DropInsertionLine(accent = p.positive)
                        }
                    }
                }
            }

            // Bottom Actions: Reset to Default & Done
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showResetDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, p.warning.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = p.warning),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset Default", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = p.accent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Done", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        // Floating Elevated Drag Preview Overlay
        val activeDragId = draggingId
        if (activeDragId != null) {
            val def = NavigationRegistry.requireById(activeDragId)
            val overlayY = (pointerRootY - rootOriginInWindow.y - dragGrabOffsetY).roundToInt()
            val accentColor = when (hoveredTarget?.location ?: draggingSourceLocation) {
                DashboardNavLocation.BOTTOM_BAR -> p.accent
                DashboardNavLocation.MORE_MENU -> p.positive
                null -> p.accent
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .offset { IntOffset(0, overlayY) }
                    .zIndex(50f)
                    .graphicsLayer {
                        scaleX = 1.03f
                        scaleY = 1.03f
                        shadowElevation = 24f
                    }
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = p.surface,
                    border = BorderStroke(1.8.dp, accentColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        accentColor.copy(alpha = 0.2f),
                                        p.surface
                                    )
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accentColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForSection(activeDragId),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = def.fullTitle,
                                color = p.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Drop in ${hoveredTarget?.location?.label ?: "area"}",
                                color = accentColor,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = p.surface,
            titleContentColor = p.textPrimary,
            textContentColor = p.textMuted,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = p.warning
                )
            },
            title = {
                Text(
                    text = "Reset Navigation Layout?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Text(
                    text = "This restores the default Bottom Navigation (Overview, Cells, History, Controls, Config, More) and More Menu (Battery Analytics, Connection, Gateway & Cloud, Firebase Usage, Alarm Settings), and unhides any hidden sections.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        controller.resetToDefault()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = p.warning,
                        contentColor = Color.Black
                    )
                ) {
                    Text("Reset to Default", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = p.textMuted)
                }
            }
        )
    }
}

@Composable
private fun NavSummaryMetric(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    accent: Color,
    palette: GigaPowerPalette
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.inset)
            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = palette.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Text(
            text = value,
            color = accent,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AreaHeaderRow(
    areaTag: String,
    title: String,
    subtitle: String,
    accent: Color,
    isDropActive: Boolean,
    palette: GigaPowerPalette
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = accent.copy(alpha = if (isDropActive) 0.28f else 0.14f),
            border = BorderStroke(1.dp, accent.copy(alpha = if (isDropActive) 0.85f else 0.45f))
        ) {
            Text(
                text = areaTag,
                color = accent,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 9.sp,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = if (isDropActive) accent else palette.textMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DropInsertionLine(accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(3.dp)
                .background(
                    Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.55f), accent))
                )
        )
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
    }
}

@Composable
private fun DraggableSectionRow(
    definition: DashboardSectionDefinition,
    icon: ImageVector,
    location: DashboardNavLocation,
    isDragging: Boolean,
    isHidden: Boolean,
    canMoveToOtherArea: Boolean,
    palette: GigaPowerPalette,
    onPositioned: (Rect) -> Unit,
    onStartDrag: (Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    onMoveArea: () -> Unit,
    onToggleVisibility: () -> Unit,
    onOpen: () -> Unit
) {
    val accent = if (location == DashboardNavLocation.BOTTOM_BAR) palette.accent else palette.positive
    val rowAlpha by animateFloatAsState(
        targetValue = when {
            isDragging -> 0.25f
            isHidden -> 0.58f
            else -> 1f
        },
        animationSpec = tween(140),
        label = "dragRowAlpha"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isDragging) 1.5.dp else 1.dp,
        animationSpec = tween(140),
        label = "dragRowBorder"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(rowAlpha)
            .onGloballyPositioned { onPositioned(it.boundsInRoot()) }
            .clip(RoundedCornerShape(13.dp))
            .background(palette.inset)
            .border(
                width = borderWidth,
                color = if (isDragging) accent else palette.border,
                shape = RoundedCornerShape(13.dp)
            )
            .pointerInput(definition.id, location) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset -> onStartDrag(offset) },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount)
                    },
                    onDragEnd = { onEndDrag() },
                    onDragCancel = { onCancelDrag() }
                )
            }
            .padding(start = 6.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Immediate drag handle (no long-press wait needed on the grip icon)
        Box(
            modifier = Modifier
                .size(width = 28.dp, height = 38.dp)
                .clip(RoundedCornerShape(8.dp))
                .pointerInput(definition.id, location) {
                    detectDragGestures(
                        onDragStart = { offset -> onStartDrag(offset) },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDragDelta(dragAmount)
                        },
                        onDragEnd = { onEndDrag() },
                        onDragCancel = { onCancelDrag() }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = "Drag ${definition.fullTitle}",
                tint = palette.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        // Section icon badge
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isHidden) palette.surface else accent.copy(alpha = 0.14f)
                )
                .border(
                    1.dp,
                    if (isHidden) palette.border else accent.copy(alpha = 0.35f),
                    RoundedCornerShape(10.dp)
                )
                .clickable(onClick = onOpen),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = definition.fullTitle,
                tint = if (isHidden) palette.textMuted else accent,
                modifier = Modifier.size(18.dp)
            )
        }

        // Title + Group + Essential / Hidden indicator
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpen)
                .padding(end = 2.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = definition.fullTitle,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(definition.group.uppercase(Locale.US))
                    if (definition.isEssential) append(" · ESSENTIAL")
                    if (isHidden) append(" · HIDDEN")
                },
                color = when {
                    isHidden -> palette.warning
                    definition.isEssential -> palette.accent
                    else -> palette.textMuted
                },
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Quick cross-area transfer button (accessible alternative to dragging)
        IconButton(
            onClick = onMoveArea,
            enabled = canMoveToOtherArea,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = if (location == DashboardNavLocation.BOTTOM_BAR) {
                    Icons.Rounded.ArrowDownward
                } else {
                    Icons.Rounded.ArrowUpward
                },
                contentDescription = if (location == DashboardNavLocation.BOTTOM_BAR) {
                    "Move ${definition.fullTitle} to More Menu"
                } else {
                    "Move ${definition.fullTitle} to Bottom Navigation"
                },
                tint = if (canMoveToOtherArea) accent else palette.textMuted.copy(alpha = 0.35f),
                modifier = Modifier.size(17.dp)
            )
        }

        // Visibility toggle (locked for essential sections)
        IconButton(
            onClick = onToggleVisibility,
            enabled = definition.isHideable,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = when {
                    !definition.isHideable -> Icons.Rounded.Lock
                    isHidden -> Icons.Rounded.VisibilityOff
                    else -> Icons.Rounded.Visibility
                },
                contentDescription = when {
                    !definition.isHideable -> "${definition.fullTitle} is always visible"
                    isHidden -> "Show ${definition.fullTitle}"
                    else -> "Hide ${definition.fullTitle}"
                },
                tint = when {
                    !definition.isHideable -> palette.textMuted.copy(alpha = 0.5f)
                    isHidden -> palette.warning
                    else -> palette.textMuted
                },
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun LockedMoreAnchorRow(palette: GigaPowerPalette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(palette.inset.copy(alpha = 0.65f))
            .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(13.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(16.dp)
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(palette.accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "More",
                tint = palette.accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "More",
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Text(
                text = "ANCHORED · ALWAYS ACCESSIBLE",
                color = palette.accent,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp
            )
        }
    }
}
