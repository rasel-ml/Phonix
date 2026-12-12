package app.mrm.phonix.lib.ui.widgets

import android.content.Context
import android.util.AttributeSet
import android.view.View.MeasureSpec.AT_MOST
import android.view.View.MeasureSpec.UNSPECIFIED
import android.view.View.MeasureSpec.getMode
import android.view.View.MeasureSpec.getSize
import android.view.View.MeasureSpec.makeMeasureSpec
import androidx.core.widget.NestedScrollView

/**
 * A scroll view that wraps its content, but is never taller than [maxVisibleHeight]: anything
 * below that stays hidden until the user scrolls to it.
 */
class MaxHeightNestedScrollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : NestedScrollView(context, attrs, defStyleAttr) {

    var maxVisibleHeight: Int = NO_LIMIT
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }

    /**
     * Height of what sits below this view in the same parent (an action bar). It is kept out of
     * the space this view may take, so a tall content can never push that bar out of the screen.
     */
    var reservedHeight: Int = 0
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val limit = if (getMode(heightMeasureSpec) == UNSPECIFIED) {
            maxVisibleHeight
        } else {
            minOf(getSize(heightMeasureSpec) - reservedHeight, maxVisibleHeight).coerceAtLeast(0)
        }
        super.onMeasure(widthMeasureSpec, makeMeasureSpec(limit, AT_MOST))
    }

    companion object {
        const val NO_LIMIT = Int.MAX_VALUE shr 2
    }
}
