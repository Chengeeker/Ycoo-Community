package ycoo.net.php

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*

internal fun galleryChromeAlpha(scrim: Float): Float {
    val t = (scrim / 0.6f).coerceIn(0f, 1f)
    return 1f - t * t * (3f - 2f * t)
}

internal fun Modifier.galleryChromeFade(backdrop: Backdrop?): Modifier =
    if (backdrop == null) this else graphicsLayer {
        val scrim = backdrop.galleryChromeScrim?.invoke()
        alpha = if (scrim != null) galleryChromeAlpha(scrim) else 1f
    }

internal data class GalleryAnchor(
    val bounds: Rect,
    val visible: Rect,
    val obscured: Float = 0f,
    val inWindow: Rect = visible,
) {
    val retainedHeight: Float get() = if (obscured > 0f) visible.top - bounds.top else 0f

    fun hostedClipTo(destination: Rect, fraction: Float): Rect = lerp(inWindow, destination, fraction)

    // Travel on the full image plane. Reveal the portion above the bar only on the fullscreen
    // half of the flight. Reversing at any progress must produce exactly the same clip.
    fun clipTo(destination: Rect, fraction: Float): Rect {
        val clip = lerp(visible, destination, fraction)
        if (obscured == 0f) return clip
        val t = ((fraction * 2f - 1f).coerceIn(0f, 1f)).let { it * it * (3f - 2f * it) }
        val imageTop = clip.top - obscured * (1f - fraction)
        val edge = visible.top + minOf(0f, destination.top - visible.top) * t
        val top = maxOf(imageTop, edge).coerceAtMost(clip.bottom)
        return Rect(clip.left, top, clip.right, clip.bottom)
    }
}

internal fun galleryAnchor(bounds: Rect, visible: Rect, header: Rect?): GalleryAnchor? {
    if (bounds.isEmpty || visible.isEmpty) return null
    if (header == null || header.isEmpty || header.top > visible.top || header.bottom <= visible.top ||
        header.left >= visible.right || header.right <= visible.left
    ) return GalleryAnchor(bounds, visible, inWindow = visible)
    if (header.bottom >= visible.bottom) return null
    return GalleryAnchor(
        bounds,
        Rect(visible.left, header.bottom, visible.right, visible.bottom),
        header.bottom - visible.top,
        inWindow = visible,
    )
}

private fun LayoutCoordinates.visibleInRoot(): Rect? {
    if (!isAttached) return null
    val screen = positionInRoot().takeIf { it.isSpecified } ?: return null
    return boundsInWindow().translate(screen - positionInWindow())
}

@Composable
internal fun Modifier.galleryHeader(): Modifier {
    val page = LocalBackdrop.current ?: return this
    // Inside the immersion placement modifier, so a translated bar has its actual screen bounds.
    return onPlaced { page.galleryHeader = it }
}

private fun LayoutCoordinates.anchorInPage(page: Backdrop?): GalleryAnchor? {
    if (!isAttached) return null
    val position = positionInRoot().takeIf { it.isSpecified } ?: return null
    val bounds = Rect(position, Size(size.width.toFloat(), size.height.toFloat()))
    val visible = boundsInWindow().translate(position - positionInWindow())
    return galleryAnchor(bounds, visible, page?.galleryHeader?.visibleInRoot())
}

internal fun GraphicsLayerScope.showGallerySource(cover: GalleryAnchor?) {
    alpha = if (cover != null) 0f else 1f
    clip = false
    shape = RectangleShape
}

internal class GalleryOrigins(internal val page: Backdrop?) {
    private val coordinates = mutableMapOf<Int, LayoutCoordinates>()
    fun track(index: Int, layout: LayoutCoordinates) { coordinates[index] = layout }
    fun anchor(index: Int) = coordinates[index]?.anchorInPage(page)
}
