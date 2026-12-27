package com.example.window

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState

/**
 * Real spatial hit-test registry allowing MediaPipe hand tracking (pinch click, hold-drag,
 * two-finger scroll) to operate actual Jetpack Compose UI controls, floating window titlebars,
 * resize handles, dock icons, and scrollable surfaces (including Android WebView) touchlessly.
 */
class VirtualPointerDispatcher {

    data class ClickTarget(
        val id: String,
        val rect: Rect,
        val zOrder: Int,
        val onClick: () -> Unit
    )

    data class DragTarget(
        val id: String,
        val rect: Rect,
        val zOrder: Int,
        val onDragDelta: (Offset) -> Unit
    )

    data class ScrollTarget(
        val id: String,
        val rect: Rect,
        val zOrder: Int,
        val onScrollDeltaY: (Float) -> Unit
    )

    private val clickTargets = java.util.concurrent.ConcurrentHashMap<String, ClickTarget>()
    private val dragTargets = java.util.concurrent.ConcurrentHashMap<String, DragTarget>()
    private val scrollTargets = java.util.concurrent.ConcurrentHashMap<String, ScrollTarget>()
    @Volatile
    private var activeDragId: String? = null

    fun registerClick(id: String, rect: Rect, zOrder: Int, onClick: () -> Unit) {
        clickTargets[id] = ClickTarget(id, rect, zOrder, onClick)
    }

    fun unregisterClick(id: String) {
        clickTargets.remove(id)
    }

    fun registerDrag(id: String, rect: Rect, zOrder: Int, onDragDelta: (Offset) -> Unit) {
        dragTargets[id] = DragTarget(id, rect, zOrder, onDragDelta)
    }

    fun unregisterDrag(id: String) {
        dragTargets.remove(id)
        if (activeDragId == id) activeDragId = null
    }

    fun registerScroll(id: String, rect: Rect, zOrder: Int, onScrollDeltaY: (Float) -> Unit) {
        scrollTargets[id] = ScrollTarget(id, rect, zOrder, onScrollDeltaY)
    }

    fun unregisterScroll(id: String) {
        scrollTargets.remove(id)
    }

    /** Returns true if a registered target was hit and clicked. */
    fun dispatchClick(screenPos: Offset): Boolean {
        val hit = clickTargets.values
            .filter { !it.rect.isEmpty && it.rect.contains(screenPos) }
            .maxByOrNull { it.zOrder }
        return if (hit != null) {
            hit.onClick()
            true
        } else {
            false
        }
    }

    fun startDrag(screenPos: Offset): Boolean {
        val hit = dragTargets.values
            .filter { !it.rect.isEmpty && it.rect.contains(screenPos) }
            .maxByOrNull { it.zOrder }
        activeDragId = hit?.id
        return hit != null
    }

    fun updateDrag(deltaPx: Offset) {
        val id = activeDragId ?: return
        dragTargets[id]?.onDragDelta?.invoke(deltaPx)
    }

    fun endDrag() {
        activeDragId = null
    }

    fun dispatchScroll(screenPos: Offset, deltaPxY: Float): Boolean {
        val hit = scrollTargets.values
            .filter { !it.rect.isEmpty && it.rect.contains(screenPos) }
            .maxByOrNull { it.zOrder }
        return if (hit != null) {
            hit.onScrollDeltaY(deltaPxY)
            true
        } else {
            false
        }
    }
}

val LocalVirtualPointer = compositionLocalOf<VirtualPointerDispatcher?> { null }

/** Registers a clickable control for real touchless hand-tracking pinch clicks. */
fun Modifier.spatialClickTarget(
    id: String,
    zOrder: Int = 10,
    onClick: () -> Unit
): Modifier = composed {
    val dispatcher = LocalVirtualPointer.current
    val currentOnClick = rememberUpdatedState(onClick)
    DisposableEffect(dispatcher, id) {
        onDispose { dispatcher?.unregisterClick(id) }
    }
    if (dispatcher == null) this else this.onGloballyPositioned { coords ->
        dispatcher.registerClick(
            id = id,
            rect = coords.boundsInRoot(),
            zOrder = zOrder,
            onClick = { currentOnClick.value() }
        )
    }
}

/** Registers a draggable surface (titlebar / resize handle) for hand hold-pinch dragging. */
fun Modifier.spatialDragTarget(
    id: String,
    zOrder: Int = 10,
    onDragDelta: (Offset) -> Unit
): Modifier = composed {
    val dispatcher = LocalVirtualPointer.current
    val currentOnDrag = rememberUpdatedState(onDragDelta)
    DisposableEffect(dispatcher, id) {
        onDispose { dispatcher?.unregisterDrag(id) }
    }
    if (dispatcher == null) this else this.onGloballyPositioned { coords ->
        dispatcher.registerDrag(
            id = id,
            rect = coords.boundsInRoot(),
            zOrder = zOrder,
            onDragDelta = { currentOnDrag.value(it) }
        )
    }
}

/** Registers a scrollable container (WebView / LazyColumn) for two-finger hand scrolling. */
fun Modifier.spatialScrollTarget(
    id: String,
    zOrder: Int = 5,
    onScrollDeltaY: (Float) -> Unit
): Modifier = composed {
    val dispatcher = LocalVirtualPointer.current
    val currentOnScroll = rememberUpdatedState(onScrollDeltaY)
    DisposableEffect(dispatcher, id) {
        onDispose { dispatcher?.unregisterScroll(id) }
    }
    if (dispatcher == null) this else this.onGloballyPositioned { coords ->
        dispatcher.registerScroll(
            id = id,
            rect = coords.boundsInRoot(),
            zOrder = zOrder,
            onScrollDeltaY = { currentOnScroll.value(it) }
        )
    }
}
