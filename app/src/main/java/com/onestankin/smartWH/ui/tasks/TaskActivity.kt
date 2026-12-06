package com.onestankin.smartWH.ui.tasks

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.onestankin.smartWH.R
import com.onestankin.smartWH.SmartWarehouseApplication
import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.onestankin.smartWH.data.remote.EmployeeAccount
import com.onestankin.smartWH.ui.settings.AccountActivity
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.data.remote.ServerConfig
import com.onestankin.smartWH.databinding.ActivityTaskBinding
import com.onestankin.smartWH.ui.scanner.ScannerActivity
import com.onestankin.smartWH.ui.settings.ThemeSettings
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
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
    private val taskUid by lazy { intent.getStringExtra(EXTRA_UID).orEmpty() }
    private val taskServer by lazy { intent.getStringExtra(EXTRA_SERVER).orEmpty() }
    private var planQty: Int = 1
    private var taskType: String = ""
    private var status: String = ""

    private val codeCheck = TaskCodeCheck()
    private var busy = false
    private var closed = false

    private val isPick get() = taskType == TaskType.PICK.apiValue
    private val currentCode get() = binding.barcodeInput.text.toString().trim()
    private val confirmation: TaskConfirmationViewModel by viewModels {
        val prefs = applicationContext.getSharedPreferences("pending_confirmations", MODE_PRIVATE)
        val key = "$taskServer|$taskId|$taskUid"
        viewModelFactory {
            initializer {
                TaskConfirmationViewModel(taskId, taskUid, repository, prefs.getBoolean(key, false)) { pending ->
                    val edit = prefs.edit()
                    if (pending) edit.putBoolean(key, true) else edit.remove(key)
                    edit.apply()
                }
            }
        }
    }

    private val editable get() = !busy && !closed && confirmation.result.value == ConfirmationState.Idle

    private val scanLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (!editable) return@registerForActivityResult
        if (result.resultCode == ScannerActivity.RESULT_WRONG_LABEL) {
            binding.barcodeInput.setText("")
            codeCheck.reject()
            showError(getString(R.string.product_wrong_label))
            updateControls()
            return@registerForActivityResult
        }
        if (result.resultCode == ScannerActivity.RESULT_MANUAL_ENTRY) {
            editBarcode()
            return@registerForActivityResult
        }
        if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val code = result.data?.getStringExtra(ScannerActivity.EXTRA_CODE).orEmpty()
        if (code.isNotBlank()) {
            // Сканирование заменяет введённый вручную код целиком.
            binding.barcodeInput.setText(code)
            binding.barcodeInput.setSelection(code.length)
            verifyCode()
        }
    }

    private val cellLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (!editable) return@registerForActivityResult
        if (result.resultCode == ScannerActivity.RESULT_MANUAL_ENTRY) {
            edit(binding.addressInput)
        } else if (result.resultCode == Activity.RESULT_OK) {
            val scanned = result.data?.getStringExtra(ScannerActivity.EXTRA_CODE) ?: return@registerForActivityResult
            binding.addressInput.setText(scanned)
            val route = intent.getStringExtra(EXTRA_CELL).orEmpty()
            if (route.split(" → ").none { it == scanned }) {
                showError(getString(R.string.cell_unexpected_address, scanned, route))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeSettings.applySaved(this)
        super.onCreate(savedInstanceState)

        binding = ActivityTaskBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bounds = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            view.updatePadding(bounds.left, bounds.top, bounds.right, bounds.bottom)
            insets
        }

        taskId = intent.getLongExtra(EXTRA_ID, 0L)
        if (taskServer != ServerConfig.baseUrl || !ServerConfig.isDemo && taskUid.isBlank()) {
            closeStaleCard()
            return
        }
        planQty = intent.getIntExtra(EXTRA_QTY, 1).coerceAtLeast(1)
        taskType = intent.getStringExtra(EXTRA_TYPE).orEmpty()
        status = savedInstanceState?.getString(STATE_STATUS) ?: intent.getStringExtra(EXTRA_STATUS).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val cell = intent.getStringExtra(EXTRA_CELL).orEmpty()
        val unit = intent.getStringExtra(EXTRA_UNIT).orEmpty()

        binding.titleText.text = title
        val number = intent.getStringExtra(EXTRA_NUMBER).orEmpty().ifBlank { taskId.toString() }
        binding.subtitleText.text = getString(R.string.pick_number, number)
        binding.skuText.text = intent.getStringExtra(EXTRA_SKU)
        binding.skuText.isVisible = binding.skuText.text.isNotBlank()
        binding.typeValue.text = typeLabel(taskType)
        binding.cellValue.text = cell
        binding.addressLabel.setText(when (taskType) {
            TaskType.PICK.apiValue -> R.string.pick_address
            TaskType.MOVE.apiValue -> R.string.pick_route
            else -> R.string.pick_destination
        })
        binding.unitValue.text = unit
        val planned = intent.getIntExtra(EXTRA_PLANNED_QTY, 0).takeIf { it > 0 }
            ?: planQty.takeUnless { intent.getStringExtra(EXTRA_STATUS) == "done" }
        val actual = intent.getIntExtra(EXTRA_ACTUAL_QTY, 0).takeIf { it > 0 }
            ?: planQty.takeIf { intent.getStringExtra(EXTRA_STATUS) == "done" }
        binding.planValue.text = formatTaskQuantity(unit, planned, actual)

        setQuantity(planQty)
        if (isPick) {
            binding.addressInput.setText(cell)
        }
        binding.barcodeLabel.setText(if (isPick) R.string.task_barcode else R.string.task_barcode_optional)
        closed = status != "new" || savedInstanceState?.getBoolean(STATE_CLOSED) == true
        if (savedInstanceState?.getBoolean(STATE_REJECTED_CODE) == true) codeCheck.reject()

        binding.backButton.setOnClickListener { finish() }
        binding.scanButton.setOnClickListener {
            scanLauncher.launch(Intent(this, ScannerActivity::class.java))
        }
        binding.verifyCodeButton.setOnClickListener { verifyCode() }
        binding.scanCell.setOnClickListener {
            cellLauncher.launch(Intent(this, ScannerActivity::class.java).putExtra(ScannerActivity.EXTRA_CELL, true))
        }
        if (!isPick) binding.addressInput.setHint(R.string.cell_optional_address)
        binding.editAddress.setOnClickListener { edit(binding.addressInput) }
        binding.decreaseButton.setOnClickListener { changeQuantity(-1) }
        binding.increaseButton.setOnClickListener { changeQuantity(1) }
        binding.changeCodeButton.setOnClickListener { editBarcode() }
        binding.skipCodeButton.setOnClickListener {
            codeCheck.skip()
            binding.barcodeInput.setText("")
            clearError()
            updateControls()
        }
        binding.barcodeInput.setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_DONE) {
                return@setOnEditorActionListener false
            }
            WindowInsetsControllerCompat(window, binding.root).hide(WindowInsetsCompat.Type.ime())
            verifyCode()
            true
        }
        binding.confirmButton.setOnClickListener {
            if (confirmation.result.value == ConfirmationState.Pending) confirmation.checkStatus() else confirm()
        }

        binding.barcodeInput.doAfterTextChanged {
            codeCheck.invalidateVerification()
            clearError()
            updateControls()
        }
        binding.qtyInput.doAfterTextChanged {
            clearError()
            updateQuantityButtons()
        }
        binding.addressInput.doAfterTextChanged { clearError() }
        updateControls()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                confirmation.checkStatus()
                confirmation.result.collectLatest { state ->
                    renderConfirmation(state)
                    if (state == ConfirmationState.Pending) {
                        delay(5_000)
                        confirmation.checkStatus()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (isFinishing) return
        if (taskServer != ServerConfig.baseUrl) closeStaleCard() else renderOperator()
    }

    private fun closeStaleCard() {
        Toast.makeText(this, R.string.task_stale, Toast.LENGTH_LONG).show()
        finish()
    }

    private fun renderOperator() {
        val employee = EmployeeAccount.active
        binding.operatorText.isVisible = !closed && !ServerConfig.isDemo
        binding.operatorText.text = when {
            employee != null && employee.login.isBlank() -> getString(R.string.task_legacy_employee, employee.name)
            employee != null -> getString(R.string.task_employee, employee.name, employee.login)
            EmployeeAccount.expired -> getString(R.string.session_expired)
            else -> getString(R.string.guest_status)
        }
    }

    private fun chooseOperator() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.session_expired)
            .setMessage(R.string.choose_operator)
            .setPositiveButton(R.string.account_sign_in) { _, _ ->
                startActivity(Intent(this, AccountActivity::class.java))
            }
            .setNegativeButton(R.string.continue_as_guest) { _, _ ->
                EmployeeAccount.continueAsGuest()
                clearError()
                renderOperator()
            }
            .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_CLOSED, closed)
        outState.putString(STATE_STATUS, status)
        outState.putString(STATE_VERIFIED_CODE, codeCheck.verifiedCode)
        outState.putBoolean(STATE_REJECTED_CODE, codeCheck.rejected)
        if (binding.errorText.isVisible) outState.putCharSequence(STATE_ERROR, binding.errorText.text)
        outState.putCharSequence(STATE_VERIFIED_PRODUCT, binding.verifiedProduct.text)
        super.onSaveInstanceState(outState)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        val verifiedCode = savedInstanceState.getString(STATE_VERIFIED_CODE)?.takeIf { it == currentCode }
        if (verifiedCode != null) {
            codeCheck.accept(verifiedCode)
            binding.verifiedProduct.text = savedInstanceState.getCharSequence(STATE_VERIFIED_PRODUCT)
            binding.verifiedCodeText.text = verifiedCode
        }
        savedInstanceState.getCharSequence(STATE_ERROR)?.let { showError(it.toString()) }
        updateControls()
    }

    private fun editBarcode() {
        codeCheck.invalidateVerification()
        updateControls()
        edit(binding.barcodeInput)
    }

    private fun edit(input: EditText) {
        input.requestFocus()
        input.selectAll()
        WindowInsetsControllerCompat(window, input).show(WindowInsetsCompat.Type.ime())
    }

    private fun changeQuantity(delta: Int) {
        val entered = binding.qtyInput.text.toString().toLongOrNull() ?: 0L
        val quantity = (entered + delta).coerceIn(1L, planQty.toLong()).toInt()
        setQuantity(quantity)
    }

    private fun setQuantity(quantity: Int) {
        binding.qtyInput.setText(String.format(Locale.ROOT, "%d", quantity))
        binding.qtyInput.setSelection(binding.qtyInput.length())
    }

    private fun updateQuantityButtons() {
        val current = binding.qtyInput.text.toString().toLongOrNull() ?: 0L
        binding.decreaseButton.isEnabled = editable && current > 1
        binding.increaseButton.isEnabled = editable && current < planQty
    }

    private fun verifyCode() {
        if (taskServer != ServerConfig.baseUrl) return closeStaleCard()
        val code = currentCode
        if (code.isEmpty()) return
        runRequest {
            val product = repository.scanProduct(taskId, code, taskUid)
            if (product.sku != binding.skuText.text.toString()) {
                throw ApiException("wrong_product", "Сервер вернул другой товар. Обновите очередь")
            }
            codeCheck.accept(code)
            clearError()
            binding.verifiedProduct.text =
                if (product.name == binding.titleText.text.toString() && product.sku == binding.skuText.text.toString()) {
                    getString(R.string.pick_verified)
                } else {
                    getString(R.string.task_verified_product, product.name, product.sku)
                }
            binding.verifiedCodeText.text = code
        }
    }

    private fun confirm() {
        if (!editable) return
        if (taskServer != ServerConfig.baseUrl) return closeStaleCard()
        if (EmployeeAccount.expired) return chooseOperator()
        val qty = binding.qtyInput.text?.toString()?.toIntOrNull()
        if (qty == null || qty !in 1..planQty) {
            showError(getString(R.string.task_qty_invalid, planQty))
            return
        }
        val code = currentCode.ifEmpty { null }
        val address = binding.addressInput.text.toString().trim().ifEmpty { null }
        if (isPick && address.isNullOrEmpty()) {
            showError(getString(R.string.task_address_required))
            binding.addressInput.requestFocus()
            return
        }
        if (!codeCheck.allows(code, isPick)) return

        clearError()
        confirmation.submit(qty, code, address)
        updateControls()
    }

    private fun renderConfirmation(state: ConfirmationState) {
        when (state) {
            ConfirmationState.Checking -> showError(getString(R.string.task_checking_outcome))
            ConfirmationState.Pending -> showError(getString(R.string.task_pending_outcome))
            ConfirmationState.StillOpen -> {
                showError(getString(R.string.task_still_open))
                confirmation.acknowledge()
            }
            is ConfirmationState.Completed -> {
                status = "done"
                closed = true
                val unit = intent.getStringExtra(EXTRA_UNIT).orEmpty()
                val quantity = "${state.quantity} $unit".trim()
                val message = if (state.alreadyDone) R.string.task_already_completed else R.string.task_completed_quantity
                Toast.makeText(this, getString(message, quantity), Toast.LENGTH_LONG).show()
                setResult(Activity.RESULT_OK)
                confirmation.acknowledge()
                finish()
            }
            is ConfirmationState.Rejected -> {
                handleError(state.error)
                confirmation.acknowledge()
            }
            else -> Unit
        }
        updateControls()
    }

    private fun runRequest(block: suspend () -> Unit) {
        if (!editable) {
            return
        }
        clearError()
        busy = true
        updateControls()
        lifecycleScope.launch {
            try {
                block()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: ApiException) {
                if (exception.code == "already_done") confirmation.checkAlreadyDone() else handleError(exception)
            } catch (exception: Exception) {
                showError(exception.message?.takeIf { it.isNotBlank() } ?: getString(R.string.task_no_server))
            } finally {
                busy = false
                updateControls()
            }
        }
    }

    private fun handleError(error: ApiException) {
        when (error.code) {
            "stale_task", "task_uid_required" -> return closeStaleCard()
            "invalid_session", "login_required" -> {
                renderOperator()
                chooseOperator()
            }
            "task_cancelled", "task_not_found" -> {
                closed = true
                status = if (error.code == "task_cancelled") "cancelled" else ""
            }
            "wrong_product", "unknown_code" -> {
                codeCheck.reject()
            }
        }
        showError(error.message)
    }

    private fun updateControls() {
        val state = confirmation.result.value
        val pending = state == ConfirmationState.Pending || state == ConfirmationState.Checking
        val code = currentCode
        val verified = codeCheck.verifiedCode == code
        binding.operatorText.isVisible = !closed && !ServerConfig.isDemo
        binding.statusText.setText(if (pending) R.string.task_outcome_unknown else when (status) {
            "new" -> R.string.pick_status_new
            "done" -> R.string.pick_status_done
            "cancelled" -> R.string.pick_status_cancelled
            else -> R.string.pick_status_closed
        })
        val done = status == "done"
        binding.statusText.setTextColor(getColor(if (done) R.color.ui_success else R.color.text_secondary))
        binding.statusText.setBackgroundResource(if (done) R.drawable.pick_verified_panel else R.drawable.ui_panel)
        val editableAddress = isPick && !closed
        binding.scanCell.isVisible = !closed
        binding.scanCell.isEnabled = editable
        binding.addressInput.isVisible = !closed
        binding.cellValue.isVisible = !editableAddress
        binding.addressLabel.labelFor = if (editableAddress) R.id.addressInput else R.id.cellValue
        binding.quantityStepper.isVisible = !closed
        binding.footer.isVisible = !closed || binding.errorText.isVisible
        binding.footerDivider.isVisible = binding.footer.isVisible
        binding.progress.isVisible = busy || state == ConfirmationState.Sending || state == ConfirmationState.Checking
        binding.confirmButton.isEnabled = state == ConfirmationState.Pending || (editable && codeCheck.allows(code, isPick))
        binding.confirmButton.setText(when {
            pending -> R.string.task_check_status
            isPick -> R.string.pick_confirm
            taskType == TaskType.MOVE.apiValue -> R.string.pick_confirm_move
            else -> R.string.pick_confirm_place
        })
        binding.confirmButton.isVisible = !closed
        binding.scanSection.isVisible = !closed
        binding.verifiedPanel.isVisible = verified
        binding.barcodeInput.isVisible = !verified
        binding.changeCodeButton.isVisible = verified
        binding.changeCodeButton.isEnabled = editable
        binding.verifyCodeButton.isVisible = !closed && code.isNotEmpty() && !verified
        binding.verifyCodeButton.isEnabled = editable
        binding.scanButton.isEnabled = editable
        binding.skipCodeButton.isVisible = !closed && !isPick && codeCheck.rejected
        binding.skipCodeButton.isEnabled = editable
        binding.scanButton.setText(if (verified) R.string.pick_rescan else R.string.task_scan_product)
        binding.qtyInput.isEnabled = editable
        binding.barcodeInput.isEnabled = editable
        binding.addressInput.isEnabled = editable
        binding.editAddress.isVisible = isPick && !closed
        binding.editAddress.isEnabled = editable
        updateQuantityButtons()
    }

    private fun showError(message: String) {
        binding.errorText.text = message
        binding.errorText.isVisible = true
    }

    private fun clearError() {
        if (!closed && !codeCheck.rejected) binding.errorText.isVisible = false
    }

    private fun typeLabel(type: String): String = when (type) {
        TaskType.PLACE.apiValue -> getString(R.string.type_place)
        TaskType.MOVE.apiValue -> getString(R.string.type_move)
        TaskType.PICK.apiValue -> getString(R.string.type_pick)
        else -> type
    }

    companion object {
        private const val STATE_CLOSED = "closed"
        private const val STATE_ERROR = "task_error"
        private const val STATE_REJECTED_CODE = "rejected_code"
        private const val STATE_STATUS = "status"
        private const val STATE_VERIFIED_CODE = "verified_code"
        private const val STATE_VERIFIED_PRODUCT = "verified_product"
        private const val EXTRA_UID = "task_uid"
        private const val EXTRA_SERVER = "task_server"
        private const val EXTRA_ID = "task_id"
        private const val EXTRA_TYPE = "task_type"
        private const val EXTRA_QTY = "task_qty"
        private const val EXTRA_PLANNED_QTY = "task_planned_qty"
        private const val EXTRA_ACTUAL_QTY = "task_actual_qty"
        private const val EXTRA_STATUS = "task_status"
        private const val EXTRA_TITLE = "task_title"
        private const val EXTRA_CELL = "task_cell"
        private const val EXTRA_UNIT = "task_unit"
        private const val EXTRA_SKU = "task_sku"
        private const val EXTRA_NUMBER = "task_number"

        fun start(context: Context, task: WarehouseTask) {
            context.startActivity(intentFor(context, task))
        }

        internal fun intentFor(context: Context, task: WarehouseTask): Intent =
            Intent(context, TaskActivity::class.java)
                .putExtra(EXTRA_ID, task.id)
                .putExtra(EXTRA_UID, task.taskUid)
                .putExtra(EXTRA_SERVER, ServerConfig.baseUrl)
                .putExtra(EXTRA_TYPE, task.type.apiValue)
                .putExtra(EXTRA_QTY, task.quantity)
                .putExtra(EXTRA_PLANNED_QTY, task.plannedQty ?: 0)
                .putExtra(EXTRA_ACTUAL_QTY, task.actualQty ?: 0)
                .putExtra(EXTRA_STATUS, task.statusKey())
                .putExtra(EXTRA_TITLE, task.title)
                .putExtra(EXTRA_CELL, task.cell)
                .putExtra(EXTRA_UNIT, task.unit)
                .putExtra(EXTRA_SKU, task.sku)
                .putExtra(EXTRA_NUMBER, task.number)

    }
}

internal fun WarehouseTask.statusKey(): String = when (status) {
    "Новое" -> "new"
    "Выполнено" -> "done"
    "Отменено" -> "cancelled"
    else -> status
}
