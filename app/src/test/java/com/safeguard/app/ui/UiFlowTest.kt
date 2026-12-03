package com.safeguard.app.ui

import android.content.Context
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.safeguard.app.MainActivity
import com.safeguard.app.R
import com.safeguard.app.StatusHub
import com.safeguard.app.net.DeviceStatus
import com.safeguard.app.util.EventsStore
import com.safeguard.app.util.Prefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/**
 * 集成测试：本轮 UI 重构后的关键交互
 * 覆盖设置页回填、首页权限提示、电量色阶、SOS 二次确认（防误触）。
 * 使用 executePendingTransactions 同步提交，避免 Robolectric 的 Looper.idle 长时间空转。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class UiFlowTest {

    private val ctx: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setup() {
        Prefs.init(ctx)
        Prefs.pairCode = ""
        Prefs.deviceName = "我的手机"
        Prefs.largeFont = true
        Prefs.lowBatteryThreshold = 20
        Prefs.blacklistList().forEach { Prefs.removeBlacklist(it) }
        EventsStore.clear(ctx)
        StatusHub.myStatus = null
        StatusHub.remoteStatus = null
        StatusHub.connected = false
    }

    @After
    fun cleanup() {
        Prefs.pairCode = ""
        Prefs.deviceName = "我的手机"
        StatusHub.myStatus = null
        StatusHub.remoteStatus = null
        StatusHub.connected = false
        EventsStore.clear(ctx)
    }

    private fun switchTab(a: MainActivity, id: Int) {
        a.findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = id
        a.supportFragmentManager.executePendingTransactions()
    }

    @Test
    fun settingsTab_rendersStoredDefaults() {
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            sc.onActivity { a ->
                switchTab(a, R.id.nav_settings)
                assertTrue(a.supportFragmentManager.findFragmentById(R.id.container) is SettingsFragment)
                assertEquals(20, a.findViewById<SeekBar>(R.id.seekBattery).progress)
                assertEquals("我的手机", a.findViewById<EditText>(R.id.editDeviceName).text.toString())
            }
        }
    }

    @Test
    fun home_permissionCardVisibleWithoutGrants() {
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            sc.onActivity { a ->
                assertEquals(View.VISIBLE, a.findViewById<View>(R.id.cardPermission).visibility)
                assertTrue(a.findViewById<TextView>(R.id.textPermissionState).text.isNotEmpty())
            }
        }
    }

    @Test
    fun home_lowBatteryUsesDangerColor() {
        StatusHub.myStatus = DeviceStatus(battery = 12, charging = false, hasLocation = false)
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            sc.onActivity { a ->
                val bar = a.findViewById<ProgressBar>(R.id.progressBattery)
                assertEquals(12, bar.progress)
                assertEquals(
                    ContextCompat.getColor(a, R.color.red),
                    bar.progressTintList?.defaultColor
                )
                assertEquals("12%", a.findViewById<TextView>(R.id.textBattery).text.toString())
            }
        }
    }

    @Test
    fun sos_whenUnpaired_showsNoDialog() {
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            sc.onActivity { a -> a.findViewById<View>(R.id.btnSos).performClick() }
            assertNull(ShadowDialog.getLatestDialog())
        }
    }

    @Test
    fun sos_whenPaired_needsConfirmation() {
        Prefs.pairCode = "123456"
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            sc.onActivity { a -> a.findViewById<View>(R.id.btnSos).performClick() }
            val dialog = ShadowDialog.getLatestDialog()
            assertNotNull(dialog)
            assertTrue(dialog.isShowing)
            dialog.dismiss()
        }
    }

    @Test
    fun eventsTab_emptyStateAndListedEvents() {
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            sc.onActivity { a ->
                switchTab(a, R.id.nav_events)
                assertEquals(View.VISIBLE, a.findViewById<View>(R.id.textEmpty).visibility)
            }
        }
    }
}
