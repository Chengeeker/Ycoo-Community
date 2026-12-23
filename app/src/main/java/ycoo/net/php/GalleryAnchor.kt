package ycoo.net.php

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

internal data class GalleryAnchor(
    val bounds: Rect,
    val visible: Rect,
    val obscured: Float = 0f,
    val obscuredBottom: Float = 0f,
) {
    // Height of the strip hidden behind a bar, measured from the image's own top edge.
    val retainedHeight: Float get() = if (obscured > 0f) visible.top - bounds.top else 0f

    // Height of the strip hidden behind the bottom bar, measured up from the image's bottom edge.
    val retainedBottom: Float get() = if (obscuredBottom > 0f) bounds.bottom - visible.bottom else 0f

    // Travel on the full image plane. Reveal the portion above the bar only on the fullscreen
    // half of the flight. Reversing at any progress must produce exactly the same clip.
    fun clipTo(destination: Rect, fraction: Float): Rect {
        val clip = lerp(visible, destination, fraction)
        if (obscured == 0f && obscuredBottom == 0f) return clip
        val t = ((fraction * 2f - 1f).coerceIn(0f, 1f)).let { it * it * (3f - 2f * it) }
        val top: Float
        val bottom: Float
        if (obscured > 0f) {
            val imageTop = clip.top - obscured * (1f - fraction)
            val edge = visible.top + minOf(0f, destination.top - visible.top) * t
            top = maxOf(imageTop, edge).coerceAtMost(clip.bottom)
        } else top = clip.top
        if (obscuredBottom > 0f) {
            val imageBottom = clip.bottom + obscuredBottom * (1f - fraction)
            val edge = visible.bottom + maxOf(0f, destination.bottom - visible.bottom) * t
            bottom = minOf(imageBottom, edge).coerceAtLeast(top)
        } else bottom = clip.bottom
        return Rect(clip.left, top, clip.right, bottom)
    }
}

internal fun galleryAnchor(bounds: Rect, visible: Rect, header: Rect?, footer: Rect? = null): GalleryAnchor? {
    if (bounds.isEmpty || visible.isEmpty) return null
    // Only the page's overlays can mask the image edges. Ancestor clipping still applies.
    var top = visible.top
    var bottom = visible.bottom
    var obscuredTop = 0f
    var obscuredBottom = 0f
    if (header != null && !header.isEmpty && header.top <= visible.top && header.bottom > visible.top &&
        header.left < visible.right && header.right > visible.left
    ) {
        if (header.bottom >= visible.bottom) return null
        obscuredTop = header.bottom - visible.top
        top = header.bottom
    }
    if (footer != null && !footer.isEmpty && footer.top < visible.bottom && footer.bottom >= visible.bottom &&
        footer.left < visible.right && footer.right > visible.left
    ) {
        if (footer.top <= top) return null
        obscuredBottom = visible.bottom - footer.top
        bottom = footer.top
    }
    if (obscuredTop == 0f && obscuredBottom == 0f) return GalleryAnchor(bounds, visible)
    return GalleryAnchor(bounds, Rect(visible.left, top, visible.right, bottom), obscuredTop, obscuredBottom)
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

@Composable
internal fun Modifier.galleryBottomBar(): Modifier {
    val page = LocalBackdrop.current ?: return this
    return onPlaced { page.galleryBottomBar = it }
}

private fun LayoutCoordinates.anchorInPage(page: Backdrop?): GalleryAnchor? {
    if (!isAttached) return null
    val position = positionInRoot().takeIf { it.isSpecified } ?: return null
    val bounds = Rect(position, Size(size.width.toFloat(), size.height.toFloat()))
    val visible = boundsInWindow().translate(position - positionInWindow())
    return galleryAnchor(bounds, visible, page?.galleryHeader?.visibleInRoot(), page?.galleryBottomBar?.visibleInRoot())
}

internal fun GraphicsLayerScope.showGallerySource(cover: GalleryAnchor?) {
    if (cover == null) {
        alpha = 1f
        clip = false
        shape = RectangleShape
        return
    }
    val top = cover.retainedHeight
    val bottom = cover.retainedBottom
    // Nothing is hidden behind a bar: the flying bitmap covers the whole source, so hide it.
    val strips = top > 0f || bottom > 0f
    alpha = if (strips) 1f else 0f
    clip = strips
    shape = if (strips) OccludedStrips(top, bottom) else RectangleShape
}

// Keep only the strips that sit behind the page's bars. The middle of the image is covered
// by the flying bitmap; these strips are what the bars show through at rest.
private class OccludedStrips(private val top: Float, private val bottom: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val t = top.coerceIn(0f, size.height)
        if (t > 0f) path.addRect(Rect(0f, 0f, size.width, t))
        val b = bottom.coerceIn(0f, size.height)
        if (b > 0f) path.addRect(Rect(0f, size.height - b, size.width, size.height))
        return if (path.isEmpty) Outline.Rectangle(Rect.Zero) else Outline.Generic(path)
    }
}

internal class GalleryOrigins(private val page: Backdrop?) {
    private val coordinates = mutableMapOf<Int, LayoutCoordinates>()
    fun track(index: Int, layout: LayoutCoordinates) { coordinates[index] = layout }
    fun anchor(index: Int) = coordinates[index]?.anchorInPage(page)
}