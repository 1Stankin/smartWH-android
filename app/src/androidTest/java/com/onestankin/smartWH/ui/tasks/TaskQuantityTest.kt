package com.onestankin.smartWH.ui.tasks

import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.onestankin.smartWH.R
import com.onestankin.smartWH.launchWarehouseFromHome
import com.onestankin.smartWH.data.mapper.toDomain
import com.onestankin.smartWH.data.remote.dto.TaskDto
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskQuantityTest {
    @Test
    fun reopenedCardDisplaysPartialQuantityAndPreservesLegacyMeaning() {
        launchWarehouseFromHome()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val completed = TaskDto(id = 7, taskUid = "1".repeat(32), type = "place", qty = 3, status = "done", unit = "упак.")
        val cases = listOf(
            completed.copy(plannedQty = 8, actualQty = 3) to "Выполнено 3 из 8 упак.",
            completed to "Выполнено 3 упак.",
            completed.copy(status = "new", qty = 8) to "По плану 8 упак.",
        )
        for ((dto, expected) in cases) {
            val intent = TaskActivity.intentFor(context, dto.toDomain())
            ActivityScenario.launch<TaskActivity>(intent).use { scenario ->
                scenario.onActivity { card ->
                    assertEquals(expected, card.findViewById<TextView>(R.id.planValue).text.toString())
                }
            }
        }
    }
}
