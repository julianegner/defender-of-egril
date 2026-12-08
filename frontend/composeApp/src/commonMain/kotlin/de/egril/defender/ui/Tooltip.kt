package de.egril.defender.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import de.egril.defender.utils.isPlatformMobile
import kotlin.math.roundToInt

/**
 * Wraps content with hover-based tooltip support.
 * The tooltip is shown when the user hovers over the content (desktop/web platforms).
 *
 * The tooltip is rendered inside a [Popup], so it is drawn in a separate overlay layer and is
 * never clipped by any parent container that clips its content (e.g. the bottom row of a
 * [androidx.compose.foundation.lazy.grid.LazyVerticalGrid]).
 *
 * The tooltip is positioned relative to the **mouse pointer**, not the element: it appears
 * centered above the pointer so the pointer and the cursor graphic never cover the text. It
 * flips below the pointer only when there is no room above, and is clamped horizontally so it
 * never touches the window edges.
 *
 * @param text Tooltip text to display, or null/empty to disable the tooltip
 * @param modifier Modifier for the wrapper Box
 * @param content The composable content to wrap
 */
@Composable
fun TooltipWrapper(
    text: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var isHovered by remember { mutableStateOf(false) }
    var pointerOffset by remember { mutableStateOf(Offset.Zero) }
    val isHoverTooltipEnabled = !isPlatformMobile && !isMobileWebBrowser()
    val density = LocalDensity.current

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is HoverInteraction.Enter -> isHovered = true
                is HoverInteraction.Exit -> isHovered = false
            }
        }
    }

    Box(
        modifier =
            modifier
                .then(
                    if (isHoverTooltipEnabled) {
                        Modifier
                            .hoverable(interactionSource = interactionSource)
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        event.changes.firstOrNull()?.let { pointerOffset = it.position }
                                    }
                                }
                            }
                    } else {
                        Modifier
                    },
                ),
    ) {
        content()
        if (isHoverTooltipEnabled && isHovered && !text.isNullOrEmpty()) {
            val cursorAboveGapPx = with(density) { 4.dp.roundToPx() }
            val cursorBelowGapPx = with(density) { 24.dp.roundToPx() }
            val edgeMarginPx = with(density) { 8.dp.roundToPx() }
            val pointerPx = pointerOffset
            Popup(
                popupPositionProvider =
                    TooltipPositionProvider(
                        pointerOffset = pointerPx,
                        cursorAboveGapPx = cursorAboveGapPx,
                        cursorBelowGapPx = cursorBelowGapPx,
                        edgeMarginPx = edgeMarginPx,
                    ),
            ) {
                TooltipBox(text = text)
            }
        }
    }
}

/**
 * Positions the tooltip relative to the mouse pointer. [pointerOffset] is local to the anchor, so
 * it is converted to window coordinates using [anchorBounds]. The tooltip sits above the pointer,
 * leaving [cursorAboveGapPx] between the tooltip and the pointer tip. It falls back below the
 * pointer, clearing the cursor graphic by [cursorBelowGapPx], only when there is no room above.
 * It is clamped horizontally so it always keeps [edgeMarginPx] from both window edges.
 */
private class TooltipPositionProvider(
    private val pointerOffset: Offset,
    private val cursorAboveGapPx: Int,
    private val cursorBelowGapPx: Int,
    private val edgeMarginPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val pointerX = anchorBounds.left + pointerOffset.x.roundToInt()
        val pointerY = anchorBounds.top + pointerOffset.y.roundToInt()

        val aboveY = pointerY - cursorAboveGapPx - popupContentSize.height
        val belowY = pointerY + cursorBelowGapPx
        val fitsAbove = aboveY >= 0
        val fitsBelow = belowY + popupContentSize.height <= windowSize.height
        val y =
            when {
                fitsAbove -> aboveY
                fitsBelow -> belowY
                // Neither side fits fully: prefer the side with more room, clamped to the window.
                else -> aboveY.coerceAtLeast(0)
            }

        val maxX = windowSize.width - edgeMarginPx - popupContentSize.width
        val centeredX = pointerX - popupContentSize.width / 2
        val x = centeredX.coerceIn(edgeMarginPx, maxX.coerceAtLeast(edgeMarginPx))

        return IntOffset(x, y)
    }
}

@Composable
private fun TooltipBox(text: String) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.inverseSurface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.inverseOnSurface,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
