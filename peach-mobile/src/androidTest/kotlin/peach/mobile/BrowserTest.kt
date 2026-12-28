package peach.mobile

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Uses the browser the way a person does, on a real phone, against a real site. */
@RunWith(AndroidJUnit4::class)
class BrowserTest {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val app = "org.peach.mobile"

    /** A new one each time, because adding to a selector changes it. */
    private val bar get() = By.res(app, "address")

    @Before
    fun start() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.startActivity(
            context.packageManager.getLaunchIntentForPackage(app)!!
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        assertNotNull(device.wait(Until.findObject(bar), 20_000))
    }

    private fun type(text: String) {
        device.findObject(bar).apply { click(); this.text = text }
        device.pressEnter()
    }

    @Test
    fun opensAnAddressFollowsALinkAndGoesBack() {
        type("example.com")
        assertTrue(device.wait(Until.hasObject(By.text("Example Domain")), 30_000))
        assertEquals("https://example.com/", device.findObject(bar).text)
        device.wait(Until.findObject(By.clazz("android.view.View").textContains("earn more")), 10_000).click()
        assertTrue(device.wait(Until.hasObject(bar.textContains("iana.org")), 30_000))
        device.pressBack()
        assertTrue(device.wait(Until.hasObject(bar.text("https://example.com/")), 30_000))
    }

    @Test
    fun saysSoWhenTheTextIsNotAnAddress() {
        type("cheap flights")
        assertEquals("cheap flights", device.findObject(bar).text)
        assertTrue(device.hasObject(bar.focused(true)))
    }
}
