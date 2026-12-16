package dev.breezy.browser.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.breezy.browser.AppSettings
import dev.breezy.browser.browser.BrowserTab
import dev.breezy.browser.browser.UrlInput
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlin.math.roundToInt

/**
 * Frosted-glass floating toolbar that can be long-pressed and dragged anywhere between the bottom
 * and top of the screen (so it never sits on top of a site's own bottom navigation). The position
 * is remembered across launches.
 */
@Composable
fun MovableBrowserBar(
    hazeState: HazeState,
    expanded: Boolean,
    tab: BrowserTab?,
    tabCount: Int,
    shieldsActive: Boolean,
    onShield: () -> Unit,
    onAddress: () -> Unit,
    onTabs: () -> Unit,
    onMenu: () -> Unit,
    onCopyLink: () -> Unit,
    mediaCount: Int = 0,
    onMedia: () -> Unit = {},
    onTranslate: () -> Unit = {},
) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 8.dp),
    ) {
        val maxPx = constraints.maxHeight.toFloat()
        var barHeight by remember { mutableIntStateOf(0) }
        val travel = (maxPx - barHeight).coerceAtLeast(0f)

        var dragging by remember { mutableStateOf(false) }
        var position by remember { mutableFloatStateOf(AppSettings.toolbarPosition) }
        LaunchedEffect(AppSettings.toolbarPosition) { if (!dragging) position = AppSettings.toolbarPosition }

        val shown by animateFloatAsState(
            targetValue = position,
            animationSpec = if (dragging) snap() else spring(dampingRatio = 0.7f, stiffness = 400f),
            label = "barPosition",
        )
        val lift by animateFloatAsState(if (dragging) 1.05f else 1f, label = "barLift")
        val haptics = LocalHapticFeedback.current
        // The gesture coroutine below outlives recompositions (it's keyed only on `travel`), so it
        // must read the *current* tab and callback, not the ones captured when it started.
        // Otherwise copying could grab the link of a tab that was switched away from or closed.
        val currentTab by rememberUpdatedState(tab)
        val currentOnCopyLink by rememberUpdatedState(onCopyLink)
        val currentOnTabs by rememberUpdatedState(onTabs)
        var rowBounds by remember { mutableStateOf(Rect.Zero) }
        var pillBounds by remember { mutableStateOf(Rect.Zero) }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { barHeight = it.height }
                .offset { IntOffset(0, -(shown * travel).roundToInt()) }
                .graphicsLayer { scaleX = lift; scaleY = lift }
                .onGloballyPositioned { rowBounds = it.boundsInRoot() }
                .pointerInput(travel) {
                    // Swipe up: open the tab switcher. Hold anywhere and drag: move the toolbar.
                    // Hold the address without moving: copy the link. Taps reach the buttons.
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        // Before the long-press timeout: "moved" if the finger travelled, "lifted" if
                        // it let go (a tap), null if it's still down (a long press).
                        val early = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull "lifted"
                                if (!ch.pressed) return@withTimeoutOrNull "lifted"
                                if ((ch.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    return@withTimeoutOrNull "moved"
                                }
                            }
                            @Suppress("UNREACHABLE_CODE") "lifted"
                        }
                        if (early == "lifted") return@awaitEachGesture // a tap: the button handles it
                        if (early == "moved") {
                            // A quick, mostly vertical upward swipe opens the tabs.
                            val threshold = 40.dp.toPx()
                            var opened = false
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                val d = ch.position - down.position
                                val upward = d.y < 0 && kotlin.math.abs(d.y) > kotlin.math.abs(d.x) * 1.5f
                                if (upward) ev.changes.forEach { it.consume() } // no click on the button below
                                if (!opened && upward && -d.y > threshold) {
                                    opened = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnTabs()
                                }
                                if (!ch.pressed) break
                            }
                            return@awaitEachGesture
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val downInRoot = rowBounds.topLeft + down.position
                        val onAddressPill = pillBounds.contains(downInRoot)
                        var moved = false
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            // Consume so the button under the finger doesn't also get a click.
                            ev.changes.forEach { it.consume() }
                            if (!ch.pressed) break
                            if (!moved && (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                moved = true
                                dragging = true
                            }
                            if (moved && travel > 0f) {
                                val dy = ch.position.y - ch.previousPosition.y
                                position = (position - dy / travel).coerceIn(0f, 1f)
                            }
                        }
                        if (moved) {
                            dragging = false
                            AppSettings.updateToolbarPosition(position)
                        } else if (onAddressPill && currentTab?.url?.isNotEmpty() == true) {
                            currentOnCopyLink()
                        }
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FrostedToolbar(
                hazeState = hazeState,
                onPillPositioned = { pillBounds = it },
                mediaCount = mediaCount,
                onMedia = onMedia,
                onTranslate = onTranslate,
                expanded = expanded || dragging,
                tab = tab,
                tabCount = tabCount,
                shieldsActive = shieldsActive,
                onShield = onShield,
                onAddress = onAddress,
                onTabs = onTabs,
                onMenu = onMenu,
            )
        }
    }
}

@Composable
private fun FrostedToolbar(
    hazeState: HazeState,
    onPillPositioned: (Rect) -> Unit,
    mediaCount: Int,
    onMedia: () -> Unit,
    onTranslate: () -> Unit,
    expanded: Boolean,
    tab: BrowserTab?,
    tabCount: Int,
    shieldsActive: Boolean,
    onShield: () -> Unit,
    onAddress: () -> Unit,
    onTabs: () -> Unit,
    onMenu: () -> Unit,
) {
    val shape = CircleShape
    val tint = MaterialTheme.colorScheme.surfaceContainerHigh
    val outline = MaterialTheme.colorScheme.outlineVariant
    val glass = remember(tint) {
        HazeBlurStyle {
            blurRadius(28.dp)
            noiseFactor(0.06f)
            colorEffects(listOf(HazeColorEffect.tint(tint.copy(alpha = 0.55f))))
            // Used when real blur isn't available (older Android): mostly opaque so text stays legible.
            fallbackColorEffect(HazeColorEffect.tint(tint.copy(alpha = 0.9f)))
        }
    }

    Row(
        modifier = Modifier
            .height(BarHeight)
            .clip(shape)
            .then(
                // Real blur needs Android 16 (API 36); older versions get the tinted surface below.
                if (AppSettings.frostedSurfaces && android.os.Build.VERSION.SDK_INT >= 36) Modifier.hazeBlur(input = HazeInput.Backdrop(hazeState), style = glass)
                // No backdrop sampling at all: a solid, slightly translucent surface.
                else Modifier.background(tint.copy(alpha = 0.94f)),
            )
            .border(1.dp, outline.copy(alpha = 0.5f), shape)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            // While scrolling down the bar shrinks to just the address; the buttons slide back in.
            AnimatedVisibility(expanded, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BarButton(onClick = onShield) {
                        BadgedBox(badge = {
                            val blocked = tab?.blockedCount ?: 0
                            if (shieldsActive && blocked > 0) {
                                Badge { Text(if (blocked > 99) "99+" else blocked.toString()) }
                            }
                        }) {
                            Icon(
                                if (shieldsActive) Icons.Rounded.Shield else Icons.Rounded.RemoveModerator,
                                contentDescription = "Shields",
                                modifier = Modifier.size(IconSize),
                            )
                        }
                    }
                    // Appears when the page is in another language (tap to translate), and stays lit while
                    // translated (tap to show the original). Nothing is translated until it's tapped.
                    val translated = tab?.translatedFrom != null
                    if (tab?.translateOffer != null || translated) {
                        BarButton(
                            onClick = onTranslate,
                            colors = if (translated) androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors()
                            else androidx.compose.material3.IconButtonDefaults.iconButtonColors(),
                        ) {
                            Icon(
                                Icons.Rounded.Translate,
                                contentDescription = if (translated) "Show original" else
                                    "Translate page from " + dev.breezy.browser.data.Translator.displayName(tab.translateOffer ?: ""),
                                modifier = Modifier.size(IconSize),
                            )
                        }
                    }
                    // Appears when the page has media that can be downloaded.
                    if (mediaCount > 0) {
                        BarButton(onClick = onMedia) {
                            BadgedBox(badge = { if (mediaCount > 1) Badge { Text(mediaCount.toString()) } }) {
                                Icon(Icons.Rounded.Download, contentDescription = "Download media on this page", modifier = Modifier.size(IconSize))
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .widthIn(min = 120.dp, max = if (mediaCount > 0) 176.dp else 224.dp)
                    .height(36.dp)
                    .onGloballyPositioned { onPillPositioned(it.boundsInRoot()) }
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onAddress)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val url = tab?.url.orEmpty()
                val secure = UrlInput.isSecure(url)
                if (tab?.isPrivate == true) {
                    Icon(Icons.Rounded.VisibilityOff, "Private tab", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.width(5.dp))
                } else if (url.isEmpty()) {
                    // No page yet (home): the pill is the search box.
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                } else {
                    Icon(
                        if (secure) Icons.Rounded.Lock else Icons.Rounded.Language,
                        contentDescription = if (secure) "Secure" else "Not secure",
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                }
                // While loading, a highlight sweeps through the address (replaces a progress bar).
                val style = MaterialTheme.typography.labelLarge
                Text(
                    text = UrlInput.display(url).ifEmpty { "Search" },
                    style = if (tab?.loading == true) style.copy(brush = shimmerBrush(LocalContentColor.current)) else style,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AnimatedVisibility(expanded, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BarButton(onClick = onTabs) {
                        Box(
                            Modifier
                                .size(19.dp)
                                .border(1.75.dp, LocalContentColor.current, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (tabCount > 99) ":D" else tabCount.toString(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                // Trim the font's built-in line spacing so the number sits dead
                                // centre in the box instead of slightly low.
                                style = androidx.compose.ui.text.TextStyle(
                                    lineHeight = 10.sp,
                                    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                                    lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                                        alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                                        trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                                    ),
                                ),
                            )
                        }
                    }
                    BarButton(onClick = onMenu) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", modifier = Modifier.size(IconSize))
                    }
                }
            }
        }
    }
}

/** Height of the floating bar: compact, close to Safari's bottom bar. Tapping the address searches. */
private val BarHeight = 48.dp
private val IconSize = 20.dp

@Composable
private fun BarButton(
    onClick: () -> Unit,
    colors: androidx.compose.material3.IconButtonColors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(),
    content: @Composable () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp), colors = colors, content = content)
}

/**
 * A soft highlight band that sweeps left to right across text, repeating: the "thinking" shimmer.
 * The band is wider than the text pill so the sweep enters and leaves smoothly.
 */
@Composable
private fun shimmerBrush(color: Color): Brush {
    val density = LocalDensity.current
    val band = with(density) { 120.dp.toPx() }
    val travel = with(density) { 300.dp.toPx() }
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -band,
        targetValue = travel,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1400, easing = LinearEasing)),
        label = "shimmerX",
    )
    val dim = color.copy(alpha = 0.38f)
    return Brush.linearGradient(
        colors = listOf(dim, color, dim),
        start = Offset(x, 0f),
        end = Offset(x + band, 0f),
        tileMode = TileMode.Clamp,
    )
}
