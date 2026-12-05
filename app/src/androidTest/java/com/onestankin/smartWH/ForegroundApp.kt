package com.onestankin.smartWH

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry

/** Enter through the exported launcher before opening a private activity on a physical device. */
internal fun launchWarehouseFromHome() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context = instrumentation.targetContext
    val launcher = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName)?.component)
    val output = instrumentation.uiAutomation.executeShellCommand("am start -W -n ${launcher.flattenToString()}")
    val result = ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().use { it.readText() }
    check("Status: ok" in result) { result }
}
