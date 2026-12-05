package com.onestankin.smartWH

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.onestankin.smartWH.ui.scanner.createProductBarcodeScanner
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class ProductBarcodeTest {
    @Test
    fun readsEncodedEan13FromPrintedWarehouseLabel() {
        // The printed caption differs from the EAN-13 encoded in the bars of SKU-0001.
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val bitmap = assets.open("sku_0001_ean13.png").use { BitmapFactory.decodeStream(it) }
        val scanner = createProductBarcodeScanner()
        try {
            val result = Tasks.await(scanner.process(InputImage.fromBitmap(bitmap, 0)), 15, TimeUnit.SECONDS)
            assertEquals(Barcode.FORMAT_EAN_13, result.single().format)
            assertEquals("2000000000015", result.single().rawValue)
        } finally {
            scanner.close()
            bitmap.recycle()
        }
    }
}
