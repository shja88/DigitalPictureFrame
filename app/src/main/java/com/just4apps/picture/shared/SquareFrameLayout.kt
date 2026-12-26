package com.just4apps.picture.shared

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout

// As high as it is wide, so a grid knows the size of its cells before their images are loaded.
class SquareFrameLayout @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {
    @Suppress("SuspiciousNameCombination")
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, widthMeasureSpec)
    }
}
