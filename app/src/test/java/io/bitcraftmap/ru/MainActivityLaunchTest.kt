package io.bitcraftmap.ru

import android.os.Looper
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = BitCraftApp::class)
class MainActivityLaunchTest {
    @Test
    fun releaseLikeStartupDoesNotCrash() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(activity.isFinishing).isFalse()
        assertThat(activity.isDestroyed).isFalse()
        val app = activity.application as BitCraftApp
        assertThat(app.container.repository).isNotNull()
        controller.pause().stop().destroy()
    }
}
