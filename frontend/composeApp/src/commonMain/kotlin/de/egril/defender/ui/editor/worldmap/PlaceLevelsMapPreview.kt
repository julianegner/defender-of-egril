package de.egril.defender.ui.editor.worldmap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.hyperether.resources.stringResource
import de.egril.defender.editor.WorldMapData
import de.egril.defender.editor.WorldMapLocationData
import de.egril.defender.editor.WorldMapPoint
import defender_of_egril.composeapp.generated.resources.*
import org.jetbrains.compose.resources.painterResource
import kotlin.math.max
import kotlin.math.roundToInt

private const val PREVIEW_HIT_RADIUS_PX = 24f
private const val TOOLTIP_GAP_PX = 12

/** Places the tooltip centered above the cursor, clamped to the window, so it never covers the pointer. */
private class AboveCursorPositionProvider(
    private val cursor: IntOffset,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x =
            (anchorBounds.left + cursor.x - popupContentSize.width / 2)
                .coerceIn(0, max(0, windowSize.width - popupContentSize.width))
        val y = (anchorBounds.top + cursor.y - popupContentSize.height - TOOLTIP_GAP_PX).coerceAtLeast(0)
        return IntOffset(x, y)
    }
}

/**
 * Schematic world map preview for the level placement dialog.
 *
 * Locations that already existed are drawn grey; locations proposed for new levels are drawn in the primary
 * color and can be dragged to a different spot. [newLocationLevelIds] maps each proposed location id to the
 * level it is created for; dragging reports the level id and the new position via [onMoveNewLocation].
 * Hovering a location shows a tooltip above the cursor with its levels; test levels are left out while
 * [hideTestLevels] is set. [highlightedLocationId] is ringed on the map, e.g. for a list entry under the pointer.
 */
@Composable
fun PlaceLevelsMapPreview(
    proposedMap: WorldMapData,
    existingLocationIds: Set<String>,
    newLocationLevelIds: Map<String, String>,
    levelTitles: Map<String, String>,
    testLevelIds: Set<String>,
    hideTestLevels: Boolean,
    highlightedLocationId: String?,
    onMoveNewLocation: (levelId: String, point: WorldMapPoint) -> Unit,
) {
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    var hoveredLocationId by remember { mutableStateOf<String?>(null) }
    var hoverPosition by remember { mutableStateOf(Offset.Zero) }
    val hoveredLocation = hoveredLocationId?.let { id -> proposedMap.locations.firstOrNull { it.id == id } }
    val latestMap by rememberUpdatedState(proposedMap)
    val latestNewLevelIds by rememberUpdatedState(newLocationLevelIds)
    val latestOnMove by rememberUpdatedState(onMoveNewLocation)
    val density = LocalDensity.current
    val mapPainter = painterResource(Res.drawable.world_map_background)
    val imageAspectRatio =
        (mapPainter.intrinsicSize.width / mapPainter.intrinsicSize.height).takeIf { it.isFinite() && it > 0f } ?: 2f
    val pathColor = MaterialTheme.colorScheme.onSurface
    val existingColor = MaterialTheme.colorScheme.outline
    val newColor = MaterialTheme.colorScheme.primary
    val markerRingColor = MaterialTheme.colorScheme.surface
    val highlightColor = MaterialTheme.colorScheme.secondary

    // The box has the image's aspect ratio and the image fills it exactly, so permille coordinates map 1:1 onto the picture.
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(imageAspectRatio)
                .onSizeChanged { sizePx = it }
                .pointerInput(proposedMap) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            when (event.type) {
                                PointerEventType.Move, PointerEventType.Enter -> {
                                    hoverPosition = event.changes.first().position
                                    hoveredLocationId = findNearestLocation(hoverPosition, sizePx, proposedMap)
                                }
                                PointerEventType.Exit -> hoveredLocationId = null
                            }
                        }
                    }
                },
    ) {
        Image(
            painter = mapPainter,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
        Canvas(
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        var draggedLevelId: String? = null
                        detectDragGestures(
                            onDragStart = { offset ->
                                draggedLevelId = findNearestNewLocation(offset, sizePx, latestMap, latestNewLevelIds)
                            },
                            onDrag = { change, _ ->
                                val levelId = draggedLevelId ?: return@detectDragGestures
                                change.consume()
                                latestOnMove(levelId, toPermille(change.position, sizePx))
                            },
                            onDragEnd = { draggedLevelId = null },
                            onDragCancel = { draggedLevelId = null },
                        )
                    },
        ) {
            val locationsById = proposedMap.locations.associateBy { it.id }
            proposedMap.paths.forEach { path ->
                val from = locationsById[path.fromLocationId] ?: return@forEach
                val to = locationsById[path.toLocationId] ?: return@forEach
                drawLine(
                    color = pathColor,
                    start = permilleToOffset(from.position, size),
                    end = permilleToOffset(to.position, size),
                    strokeWidth = with(density) { 2.dp.toPx() },
                )
            }
            proposedMap.locations.forEach { loc ->
                val isNew = loc.id in newLocationLevelIds
                val isExisting = loc.id in existingLocationIds
                if (isNew || isExisting) {
                    val center = permilleToOffset(loc.position, size)
                    val radius = with(density) { (if (isNew) 7.dp else 4.dp).toPx() }
                    drawCircle(color = if (isNew) newColor else existingColor, radius = radius, center = center)
                    val ringWidth = with(density) { 1.dp.toPx() }
                    drawCircle(color = markerRingColor, radius = radius, center = center, style = Stroke(width = ringWidth))
                }
            }
            proposedMap.locations.firstOrNull { it.id == highlightedLocationId }?.let { loc ->
                drawCircle(
                    color = highlightColor,
                    radius = with(density) { 12.dp.toPx() },
                    center = permilleToOffset(loc.position, size),
                    style = Stroke(width = with(density) { 3.dp.toPx() }),
                )
            }
        }
        hoveredLocation?.let { loc ->
            Popup(
                popupPositionProvider =
                    AboveCursorPositionProvider(
                        IntOffset(hoverPosition.x.roundToInt(), hoverPosition.y.roundToInt()),
                    ),
                properties = PopupProperties(focusable = false),
            ) {
                LocationTooltip(
                    location = loc,
                    isNew = loc.id in newLocationLevelIds,
                    levelTitles = levelTitles,
                    testLevelIds = testLevelIds,
                    hideTestLevels = hideTestLevels,
                )
            }
        }
    }
}

@Composable
private fun LocationTooltip(
    location: WorldMapLocationData,
    isNew: Boolean,
    levelTitles: Map<String, String>,
    testLevelIds: Set<String>,
    hideTestLevels: Boolean,
) {
    val visibleLevelIds = location.levelIds.filter { !hideTestLevels || it !in testLevelIds }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 4.dp,
    ) {
        Column(modifier = Modifier.padding(8.dp).widthIn(max = 260.dp)) {
            Text(text = location.name, style = MaterialTheme.typography.titleSmall)
            Text(
                text =
                    stringResource(
                        if (isNew) Res.string.place_levels_tooltip_new_location else Res.string.place_levels_tooltip_existing_location,
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (visibleLevelIds.isEmpty()) {
                Text(
                    text = stringResource(Res.string.place_levels_tooltip_no_levels),
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Text(
                    text = stringResource(Res.string.place_levels_tooltip_levels),
                    style = MaterialTheme.typography.labelMedium,
                )
                visibleLevelIds.forEach { id ->
                    Text(text = "- ${levelTitles[id] ?: id}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun permilleToOffset(
    point: WorldMapPoint,
    size: Size,
): Offset = Offset(point.x / 1000f * size.width, point.y / 1000f * size.height)

private fun toPermille(
    position: Offset,
    size: IntSize,
): WorldMapPoint {
    val width = max(1, size.width).toFloat()
    val height = max(1, size.height).toFloat()
    return WorldMapPoint(
        x = (position.x / width * 1000f).roundToInt().coerceIn(0, 1000),
        y = (position.y / height * 1000f).roundToInt().coerceIn(0, 1000),
    )
}

private fun findNearestNewLocation(
    offset: Offset,
    size: IntSize,
    map: WorldMapData,
    newLocationLevelIds: Map<String, String>,
): String? {
    if (size.width == 0 || size.height == 0) return null
    val canvasSize = Size(size.width.toFloat(), size.height.toFloat())
    var best: String? = null
    var bestDistance = PREVIEW_HIT_RADIUS_PX
    map.locations.forEach { loc ->
        val levelId = newLocationLevelIds[loc.id] ?: return@forEach
        val distance = (permilleToOffset(loc.position, canvasSize) - offset).getDistance()
        if (distance <= bestDistance) {
            best = levelId
            bestDistance = distance
        }
    }
    return best
}

private fun findNearestLocation(
    offset: Offset,
    size: IntSize,
    map: WorldMapData,
): String? {
    if (size.width == 0 || size.height == 0) return null
    val canvasSize = Size(size.width.toFloat(), size.height.toFloat())
    var best: String? = null
    var bestDistance = PREVIEW_HIT_RADIUS_PX
    map.locations.forEach { loc ->
        val distance = (permilleToOffset(loc.position, canvasSize) - offset).getDistance()
        if (distance <= bestDistance) {
            best = loc.id
            bestDistance = distance
        }
    }
    return best
}
