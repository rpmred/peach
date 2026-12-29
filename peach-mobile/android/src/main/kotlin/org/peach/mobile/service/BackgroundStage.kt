package org.peach.mobile.service

import android.app.Presentation
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.hardware.display.VirtualDisplayConfig
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout

/**
 * Low-frame-rate offscreen VirtualDisplay hosting live [WebView] surfaces when the app is backgrounded
 * or for signed-out `get` pages without burning Android 17 background CPU budget.
 */
class BackgroundStage(context: Context) : AutoCloseable {
    private val metrics = context.resources.displayMetrics
    private val images = ImageReader.newInstance(metrics.widthPixels.coerceAtLeast(720), metrics.heightPixels.coerceAtLeast(1280), PixelFormat.RGBA_8888, 2)
    private val display: VirtualDisplay
    private val presentation: Presentation
    private val container: FrameLayout

    init {
        images.setOnImageAvailableListener({ it.acquireLatestImage()?.close() }, Handler(Looper.getMainLooper()))
        val dm = context.getSystemService(DisplayManager::class.java)
        val w = images.width; val h = images.height
        display = if (Build.VERSION.SDK_INT >= 34) {
            dm.createVirtualDisplay(
                VirtualDisplayConfig.Builder("peach-stage", w, h, metrics.densityDpi)
                    .setSurface(images.surface)
                    .setFlags(DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY)
                    .setRequestedRefreshRate(MAX_BACKGROUND_FPS)
                    .build(),
            )!!
        } else {
            dm.createVirtualDisplay("peach-stage", w, h, metrics.densityDpi, images.surface, DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY)
        }
        presentation = Presentation(context, display.display)
        container = FrameLayout(presentation.context)
        presentation.setContentView(container)
        presentation.show()
    }

    fun attach(view: View, behind: Boolean = false) {
        (view.parent as? ViewGroup)?.removeView(view)
        container.addView(view, if (behind) 0 else container.childCount, FrameLayout.LayoutParams(-1, -1))
    }

    override fun close() {
        container.removeAllViews()
        presentation.dismiss()
        display.release()
        images.close()
    }

    private companion object {
        const val MAX_BACKGROUND_FPS = 10f
    }
}
