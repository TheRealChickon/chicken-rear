package dev.kb896.aiusage.ui

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import dev.kb896.aiusage.data.ConfigStore
import dev.kb896.aiusage.data.PanelConfig
import dev.kb896.aiusage.service.Graph
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The companion screen builds in both themes with no Shizuku and no notification access (as on a
 * fresh install with Shizuku stopped): home, which is the Compose page, and Advanced under it,
 * and nothing throws.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GymWalletUiTest {
    @After fun reset() {
        dev.kb896.aiusage.ui.glass.Ink.dark = true
        ConfigStore(ApplicationProvider.getApplicationContext()).save(PanelConfig.FRESH)
    }

    private fun texts(v: View, into: MutableList<String> = ArrayList()): List<String> {
        if (v is TextView) into += v.text.toString()
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), into)
        return into
    }

    @Test fun gymSetting() {
        org.robolectric.util.ReflectionHelpers.setStaticField(android.os.Build::class.java, "DEVICE", "popsicle")
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val activity = controller.get()
        val config = PanelConfig.decode("""{"rearMode":"COMPANION"}""")
        assertTrue(!config.gymWallet)
        assertTrue(PanelConfig.decode(PanelConfig.encode(config.copy(gymWallet = true))).gymWallet)
        ConfigStore(activity).save(config)
        val screen = CompanionScreen(activity, Graph.of(activity)) {}
        activity.setContentView(screen.root)
        controller.start().resume()
        screen.resume()
        screen.open(CompanionScreen.Page.ADVANCED)
        assertTrue(texts(screen.root).any { it.contains("Double-press power for Mi Wallet") })
        controller.pause().stop().destroy()
    }
}
