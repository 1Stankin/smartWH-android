package com.onestankin.smartWH

import android.graphics.BitmapFactory
import android.os.SystemClock
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.android.material.textfield.TextInputLayout
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.onestankin.smartWH.data.remote.EmployeeAccount
import com.onestankin.smartWH.data.remote.InviteCode
import com.onestankin.smartWH.data.remote.ServerConfig
import com.onestankin.smartWH.ui.scanner.createQrScanner
import com.onestankin.smartWH.ui.settings.AccountActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class EmployeeAccountTest {
    @Test
    fun readsInvitationQrInRegistrationMode() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val bitmap = assets.open("employee_invitation_qr.png").use { BitmapFactory.decodeStream(it) }
        val scanner = createQrScanner()
        try {
            val result = Tasks.await(scanner.process(InputImage.fromBitmap(bitmap, 0)), 15, TimeUnit.SECONDS).single()
            assertEquals(Barcode.FORMAT_QR_CODE, result.format)
            assertEquals("ABCDEF123456", InviteCode.fromQr(result.rawValue.orEmpty()))
        } finally {
            scanner.close()
            bitmap.recycle()
        }
    }

    @Test
    fun demoLinksBackToConnectionSettings() {
        launchWarehouseFromHome()
        assumeTrue(EmployeeAccount.name == null)
        val server = ServerConfig.baseUrl
        try {
            ServerConfig.baseUrl = "https://example.com/api/"
            ActivityScenario.launch(MainActivity::class.java).use { screen ->
                val instrument = InstrumentationRegistry.getInstrumentation()
                val monitor = instrument.addMonitor(AccountActivity::class.java.name, null, false)
                val account = try {
                    screen.onActivity { activity ->
                        activity.findViewById<View>(R.id.navigation_settings).performClick()
                        activity.supportFragmentManager.executePendingTransactions()
                        activity.findViewById<View>(R.id.openAccount).performClick()
                    }
                    checkNotNull(instrument.waitForMonitorWithTimeout(monitor, 5000))
                } finally {
                    instrument.removeMonitor(monitor)
                }
                instrument.runOnMainSync {
                    val configure = account.findViewById<View>(R.id.configureServer)
                    assertTrue(configure.isShown)
                    configure.performClick()
                }
                var focused = false
                val deadline = SystemClock.elapsedRealtime() + 5000
                while (!focused && SystemClock.elapsedRealtime() < deadline) {
                    screen.onActivity {
                        focused = it.hasWindowFocus() && it.findViewById<View>(R.id.serverUrlInput).hasFocus()
                    }
                    if (!focused) SystemClock.sleep(50)
                }
                assertTrue("При возврате из деморежима фокус должен перейти в поле адреса склада", focused)
            }
        } finally {
            ServerConfig.baseUrl = server
        }
    }

    @Test
    fun registrationRequiresAnInvitation() {
        launchWarehouseFromHome()
        assumeTrue(EmployeeAccount.name == null)
        val server = ServerConfig.baseUrl
        try {
            ServerConfig.baseUrl = "https://warehouse.invalid/"
            ActivityScenario.launch(AccountActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    assertTrue(!activity.findViewById<View>(R.id.scanInvite).isShown)
                    activity.findViewById<View>(R.id.registerMode).performClick()
                    assertTrue(activity.findViewById<View>(R.id.scanInvite).isShown)
                    activity.findViewById<View>(R.id.submit).performClick()
                    assertEquals(activity.getString(R.string.account_missing_code),
                        activity.findViewById<TextInputLayout>(R.id.codeLayout).error.toString())
                }
            }
        } finally {
            ServerConfig.baseUrl = server
        }
    }
}
