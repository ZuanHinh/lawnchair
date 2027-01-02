package app.lawnchair.util

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.SurfaceControl
import app.lawnchair.preferences.PreferenceManager
import com.android.launcher3.Launcher

/** Blur over the home screen while an app opens or closes. */
object AppBlur {
    private var running: ValueAnimator? = null

    @JvmStatic
    fun open(launcher: Launcher, totalMs: Long) = start(launcher, 0f, 1f, totalMs)

    @JvmStatic
    fun close(launcher: Launcher) = start(launcher, 1f, 0f, 0L)

    private fun start(launcher: Launcher, from: Float, to: Float, holdUntilMs: Long) {
        running?.cancel()
        val parent = launcher.dragLayer.viewRootImpl?.surfaceControl ?: return
        if (!launcher.windowManager.isCrossWindowBlurEnabled) return
        val prefs = PreferenceManager.getInstance(launcher)
        val maxRadius = prefs.appBlur.get() * launcher.resources.displayMetrics.density
        if (maxRadius <= 0f) return
        val rampMs = prefs.appBlurDuration.get().toLong().coerceAtLeast(1L)
        val totalMs = maxOf(rampMs, holdUntilMs)

        val layer = SurfaceControl.Builder()
            .setName("App blur layer")
            .setParent(parent)
            .setOpaque(false)
            .setHidden(false)
            .setEffectLayer()
            .build()
        // Applied directly, so it does not wait for the launcher to draw a frame.
        running = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = totalMs
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                val ramp = (it.animatedFraction * totalMs / rampMs).coerceAtMost(1f)
                val radius = ((from + (to - from) * ramp) * maxRadius).toInt()
                if (layer.isValid) {
                    SurfaceControl.Transaction().setBackgroundBlurRadius(layer, radius).apply()
                }
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        SurfaceControl.Transaction().remove(layer).apply()
                    }
                },
            )
            start()
        }
    }
}
