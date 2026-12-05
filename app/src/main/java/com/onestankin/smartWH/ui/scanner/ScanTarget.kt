package com.onestankin.smartWH.ui.scanner

import android.graphics.Matrix
import android.graphics.RectF
import android.view.View
import android.widget.ImageView

/** The drawable and the preview are siblings in the same FrameLayout. */
internal fun ImageView.targetBoundsIn(preview: View): RectF {
    val bounds = RectF(drawable.bounds)
    imageMatrix.mapRect(bounds)
    bounds.offset((left + paddingLeft - preview.left).toFloat(), (top + paddingTop - preview.top).toFloat())
    return bounds
}

internal fun codesInsideFrame(detected: List<Pair<String, RectF>>, imageToPreview: Matrix, frame: RectF): Set<String> {
    val codes = mutableSetOf<String>()
    for ((value, bounds) in detected) {
        val displayed = RectF()
        imageToPreview.mapRect(displayed, bounds)
        if (!displayed.isEmpty && frame.contains(displayed)) codes.add(value)
    }
    return codes
}
