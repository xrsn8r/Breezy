package dev.breezy.browser.browser

import android.content.Context
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

/**
 * Pull-to-refresh that gives a haptic tick when the pull passes the point where letting go will
 * refresh, and a lighter one if you pull back above it (so you can feel when it's armed).
 */
class HapticSwipeRefreshLayout(context: Context) : SwipeRefreshLayout(context) {
    /** Pull distance (after SwipeRefreshLayout's 0.5 drag rate) at which release refreshes. */
    private val trigger = 64f * resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downY = 0f
    private var past = false

    init {
        // Set explicitly so the haptic and the actual refresh use the same threshold.
        setDistanceToTriggerSync(trigger.toInt())
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) { downY = ev.y; past = false }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val handled = super.onTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_MOVE && isEnabled && !isRefreshing) {
            // Mirrors SwipeRefreshLayout: drag starts after the touch slop, at half the finger's speed.
            val pulled = (ev.y - downY - slop) * 0.5f
            if (!past && pulled > trigger) {
                past = true
                performHapticFeedback(
                    if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                    else HapticFeedbackConstants.VIRTUAL_KEY,
                )
            } else if (past && pulled < trigger) {
                past = false
                if (Build.VERSION.SDK_INT >= 34) performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE)
            }
        }
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) past = false
        return handled
    }
}
