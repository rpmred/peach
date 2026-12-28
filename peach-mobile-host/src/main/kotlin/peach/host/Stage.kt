package peach.host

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
 * A display that exists only in memory, where pages live while nobody looks at them. A page there is
 * laid out and drawn as on the screen, so it works the same with another app in front or the phone locked.
 */
class Stage(context: Context) {
    /** How many pictures were drawn here. Nobody sees them, so the fewer the better. */
    @Volatile var pictures = 0
        private set

    private val images: ImageReader
    private val display: VirtualDisplay
    private val window: Presentation
    private val floor: FrameLayout

    init {
        val size = context.resources.displayMetrics
        val manager = context.getSystemService(DisplayManager::class.java)
        images = ImageReader.newInstance(size.widthPixels, size.heightPixels, PixelFormat.RGBA_8888, 3)
        images.setOnImageAvailableListener({ it.acquireLatestImage()?.close(); pictures++ }, Handler(Looper.getMainLooper()))
        display = if (Build.VERSION.SDK_INT >= 34) {
            // Android ends an app that uses much processor time with the screen off, and drawing is most of it.
            manager.createVirtualDisplay(
                VirtualDisplayConfig.Builder("peach", size.widthPixels, size.heightPixels, size.densityDpi)
                    .setSurface(images.surface)
                    .setFlags(DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY)
                    .setRequestedRefreshRate(PICTURES_A_SECOND)
                    .build(),
            )!!
        } else {
            manager.createVirtualDisplay(
                "peach", size.widthPixels, size.heightPixels, size.densityDpi, images.surface,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY,
            )
        }
        window = Presentation(context, display.display)
        floor = FrameLayout(window.context)
        window.setContentView(floor)
        window.show()
    }

    /** Put a page here. The one that came first stays on top, so that it keeps its size and its focus. */
    fun put(view: View, behind: Boolean = false) {
        (view.parent as? ViewGroup)?.removeView(view)
        floor.addView(view, if (behind) 0 else floor.childCount, FrameLayout.LayoutParams(-1, -1))
    }

    fun close() {
        floor.removeAllViews()
        window.dismiss()
        display.release()
        images.close()
    }

    private companion object {
        const val PICTURES_A_SECOND = 10f
    }
}
