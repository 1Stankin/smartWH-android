package com.onestankin.smartWH.ui.tasks

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.onestankin.smartWH.R
import com.onestankin.smartWH.SmartWarehouseApplication
import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.databinding.ActivityTaskBinding
import com.onestankin.smartWH.ui.scanner.ScannerActivity
import com.onestankin.smartWH.ui.settings.ThemeSettings
import kotlinx.coroutines.launch

/**
 * Экран выполнения задания: фактическое количество, сканирование штрихкода
 * для отбора и подтверждение на сервере.
 */
class TaskActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTaskBinding

    private val repository by lazy {
        (application as SmartWarehouseApplication).container.taskRepository
    }

    private var taskId: Long = 0L
    private var planQty: Int = 1
    private var taskType: String = ""

    private val scanLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val code = result.data?.getStringExtra(ScannerActivity.EXTRA_CODE).orEmpty()
        if (code.isNotBlank()) {
            // Сканирование заменяет введённый вручную код целиком.
            binding.barcodeInput.setText(code)
            binding.barcodeInput.setSelection(code.length)
            clearError()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeSettings.applySaved(this)
        super.onCreate(savedInstanceState)

        binding = ActivityTaskBinding.inflate(layoutInflater)
        setContentView(binding.root)

        taskId = intent.getLongExtra(EXTRA_ID, 0L)
        planQty = intent.getIntExtra(EXTRA_QTY, 1).coerceAtLeast(1)
        taskType = intent.getStringExtra(EXTRA_TYPE).orEmpty()
        val status = intent.getStringExtra(EXTRA_STATUS).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val cell = intent.getStringExtra(EXTRA_CELL).orEmpty()
        val unit = intent.getStringExtra(EXTRA_UNIT).orEmpty()

        binding.titleText.text = title
        binding.subtitleText.text = getString(R.string.task_number_format, taskId.toString())
        binding.typeValue.text = typeLabel(taskType)
        binding.cellValue.text = cell
        binding.planValue.text = if (unit.isBlank()) planQty.toString() else "$planQty $unit"

        binding.qtyInput.setText(planQty.toString())
        binding.barcodeLayout.hint = if (taskType == TaskType.PICK.apiValue) {
            getString(R.string.task_barcode)
        } else {
            getString(R.string.task_barcode_optional)
        }

        binding.backButton.setOnClickListener { finish() }

        binding.scanButton.setOnClickListener {
            scanLauncher.launch(
                Intent(this, ScannerActivity::class.java)
            )
        }

        // Любое изменение кода снимает прошлую ошибку: иначе после
        // «Это другой товар» пользователь вводит новый код, а красный
        // текст остаётся и путает, что произошло.
        binding.barcodeInput.doAfterTextChanged {
            clearError()
        }
        binding.qtyInput.doAfterTextChanged {
            clearError()
        }

        val isNew = status == "new" || status.isBlank()
        if (!isNew) {
            binding.errorText.text = getString(R.string.task_already_processed)
            binding.errorText.visibility = View.VISIBLE
            binding.progress.visibility = View.GONE
            binding.confirmButton.isEnabled = false
            binding.scanButton.isEnabled = false
            binding.qtyInput.isEnabled = false
            binding.barcodeInput.isEnabled = false
            binding.confirmButton.text = getString(R.string.task_confirm)
            binding.confirmButton.alpha = 0.5f
            binding.scanButton.alpha = 0.5f
        } else {
            binding.confirmButton.setOnClickListener { confirm() }
        }
    }

    private fun confirm() {
        val qty = binding.qtyInput.text?.toString()?.toIntOrNull() ?: 0
        if (qty !in 1..planQty) {
            showError(getString(R.string.task_qty_invalid, planQty))
            return
        }

        val code = binding.barcodeInput.text?.toString()?.trim().orEmpty()
        if (taskType == TaskType.PICK.apiValue && code.isEmpty()) {
            showError(getString(R.string.task_code_required))
            return
        }

        binding.errorText.visibility = View.GONE
        setBusy(true)

        lifecycleScope.launch {
            try {
                val response = repository.confirmTask(
                    id = taskId,
                    actualQty = qty,
                    scannedCode = code.ifEmpty { null },
                )

                if (!response.ok) {
                    setBusy(false)
                    showError(
                        response.message.ifBlank {
                            getString(R.string.task_already_processed)
                        }
                    )
                    return@launch
                }

                Toast.makeText(
                    this@TaskActivity,
                    R.string.task_success,
                    Toast.LENGTH_SHORT
                ).show()

                setResult(Activity.RESULT_OK)
                finish()
            } catch (exception: ApiException) {
                setBusy(false)
                showError(exception.message)
            } catch (exception: Exception) {
                setBusy(false)
                showError(
                    exception.message?.takeIf { it.isNotBlank() }
                        ?: getString(R.string.task_no_server)
                )
            }
        }
    }

    private fun setBusy(busy: Boolean) {
        binding.progress.visibility = if (busy) View.VISIBLE else View.GONE
        binding.confirmButton.isEnabled = !busy
        binding.scanButton.isEnabled = !busy
        binding.qtyInput.isEnabled = !busy
        binding.barcodeInput.isEnabled = !busy
        if (busy) {
            binding.confirmButton.text = getString(R.string.task_processing)
        } else {
            binding.confirmButton.text = getString(R.string.task_confirm)
        }
    }

    private fun showError(message: String) {
        binding.errorText.text = message
        binding.errorText.visibility = View.VISIBLE

        // При ошибке сервера поле кода чаще всего неверное: очищаем его
        // и ставим курсор туда, чтобы можно было сразу отсканировать
        // или ввести заново, не дописывая к старому значению.
        if (taskType == TaskType.PICK.apiValue && binding.barcodeInput.isEnabled) {
            binding.barcodeInput.setText("")
            binding.barcodeInput.requestFocus()
        }
    }

    private fun clearError() {
        if (binding.errorText.visibility == View.VISIBLE) {
            binding.errorText.text = ""
            binding.errorText.visibility = View.GONE
        }
    }

    private fun typeLabel(type: String): String = when (type) {
        TaskType.PLACE.apiValue -> getString(R.string.type_place)
        TaskType.MOVE.apiValue -> getString(R.string.type_move)
        TaskType.PICK.apiValue -> getString(R.string.type_pick)
        else -> type
    }

    companion object {
        private const val EXTRA_ID = "task_id"
        private const val EXTRA_TYPE = "task_type"
        private const val EXTRA_QTY = "task_qty"
        private const val EXTRA_STATUS = "task_status"
        private const val EXTRA_TITLE = "task_title"
        private const val EXTRA_CELL = "task_cell"
        private const val EXTRA_UNIT = "task_unit"

        fun start(context: Context, task: WarehouseTask) {
            context.startActivity(
                Intent(context, TaskActivity::class.java)
                    .putExtra(EXTRA_ID, task.id)
                    .putExtra(EXTRA_TYPE, task.type.apiValue)
                    .putExtra(EXTRA_QTY, task.quantity)
                    .putExtra(EXTRA_STATUS, task.statusKey())
                    .putExtra(EXTRA_TITLE, task.title)
                    .putExtra(EXTRA_CELL, task.cell)
                    .putExtra(EXTRA_UNIT, task.unit)
            )
        }

        /**
         * В модель попадает человекочитаемый статус, а экран сравнивает
         * машинные значения API.
         */
        private fun WarehouseTask.statusKey(): String = when (status) {
            "Новое" -> "new"
            "Выполнено" -> "done"
            "Отменено" -> "cancelled"
            else -> status
        }
    }
}
