package com.onestankin.smartWH.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.textfield.TextInputLayout
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.remote.EmployeeAccount
import com.onestankin.smartWH.data.remote.InviteCode
import com.onestankin.smartWH.data.remote.ServerConfig
import com.onestankin.smartWH.databinding.ActivityAccountBinding
import com.onestankin.smartWH.ui.common.SegmentSwitchAnimator
import com.onestankin.smartWH.ui.scanner.ScannerActivity
import kotlinx.coroutines.launch

class AccountActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAccountBinding
    private val model: AccountViewModel by viewModels()
    private var scanServer: String? = null
    private var displayedServer: String? = null
    private val registration get() = binding.mode.checkedButtonId == R.id.registerMode

    private val scanner = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val sameServer = ServerConfig.baseUrl == scanServer
        scanServer = null
        if (!sameServer || !registration || !EmployeeAccount.serverReady || EmployeeAccount.name != null) {
            return@registerForActivityResult
        }
        when (result.resultCode) {
            Activity.RESULT_OK -> {
                val code = InviteCode.fromManual(result.data?.getStringExtra(ScannerActivity.EXTRA_CODE).orEmpty())
                    ?: return@registerForActivityResult
                binding.code.setText(code)
                binding.codeLayout.error = null
                binding.fullName.requestFocus()
                model.codeScanned()
            }
            ScannerActivity.RESULT_MANUAL_ENTRY -> {
                binding.code.requestFocus()
                WindowCompat.getInsetsController(window, binding.code).show(WindowInsetsCompat.Type.ime())
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeSettings.applySaved(this)
        super.onCreate(savedInstanceState)
        binding = ActivityAccountBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bounds = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime()
            )
            view.updatePadding(bounds.left, bounds.top, bounds.right, bounds.bottom)
            insets
        }
        scanServer = savedInstanceState?.getString(SCAN_SERVER)
        binding.back.setOnClickListener { finish() }
        binding.configureServer.setOnClickListener {
            setResult(RESULT_CONFIGURE_SERVER)
            finish()
        }
        SegmentSwitchAnimator(binding.modeIndicator, binding.mode)
        binding.mode.addOnButtonCheckedListener { _, _, checked ->
            if (checked) {
                model.clearMessage()
                clearErrors()
                render(model.status.value)
            }
        }
        binding.scanInvite.setOnClickListener {
            scanServer = ServerConfig.baseUrl
            scanner.launch(Intent(this, ScannerActivity::class.java).putExtra(ScannerActivity.EXTRA_INVITATION, true))
        }
        binding.submit.setOnClickListener { submit() }
        binding.password.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else false
        }
        binding.signOut.setOnClickListener { model.logout() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.status.collect { render(it) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (displayedServer != null && displayedServer != ServerConfig.baseUrl) {
            binding.code.text?.clear()
            binding.password.text?.clear()
            model.clearMessage()
        }
        displayedServer = ServerConfig.baseUrl
        render(model.status.value)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(SCAN_SERVER, scanServer)
    }

    private fun render(state: AccountStatus) {
        val member = EmployeeAccount.active
        val ready = EmployeeAccount.serverReady
        val server = Uri.parse(ServerConfig.baseUrl)
        val address = server.buildUpon().encodedAuthority(server.encodedAuthority?.substringAfterLast('@')).build()
        binding.server.text = if (ServerConfig.isDemo) getString(R.string.account_server_demo)
            else getString(R.string.account_server, address)
        binding.form.isVisible = member == null && ready
        binding.identity.isVisible = !ServerConfig.isDemo
        binding.signOut.isVisible = member != null
        val localHttp = ready && !EmployeeAccount.credentialTransport(ServerConfig.baseUrl, debug = false)
        binding.setupHint.setText(if (localHttp) R.string.account_lan_warning else R.string.account_setup_hint)
        binding.setupHint.isVisible = !ready || localHttp
        binding.configureServer.isVisible = !ready
        binding.identity.text = when {
            member != null && member.expiresAt == null -> getString(R.string.legacy_account, member.name)
            member?.expiresAt != null -> getString(
                R.string.active_account, member.name, member.login,
                getString(if (member.role == "admin") R.string.role_admin else R.string.role_employee),
                java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
                    .format(java.util.Date(member.expiresAt)),
            )
            EmployeeAccount.expired -> getString(R.string.session_expired)
            else -> getString(R.string.guest_status)
        }
        if (member != null) {
            binding.password.text?.clear()
            binding.code.text?.clear()
        }
        binding.registrationFields.isVisible = registration
        binding.passwordLayout.hint = getString(if (registration) R.string.account_registration_password else R.string.account_password)
        binding.submit.setText(if (registration) R.string.account_register else R.string.account_sign_in)
        for (view in listOf(binding.submit, binding.scanInvite, binding.loginMode, binding.registerMode,
                binding.signOut, binding.codeLayout, binding.nameLayout, binding.loginLayout, binding.passwordLayout)) {
            view.isEnabled = !state.busy
        }
        showMessage(when {
            state.busy -> getString(R.string.account_busy)
            state.detail != null -> state.detail
            state.messageId != 0 -> getString(state.messageId)
            else -> null
        })
    }

    private fun showMessage(text: String?) {
        binding.status.text = text
        binding.status.isVisible = !text.isNullOrEmpty()
    }

    private fun clearErrors() {
        for (layout in listOf(binding.codeLayout, binding.nameLayout, binding.loginLayout, binding.passwordLayout)) {
            layout.error = null
        }
    }

    private fun invalid(field: TextInputLayout, message: Int) {
        field.error = getString(message)
        field.editText?.requestFocus()
    }

    private fun submit() {
        if (model.status.value.busy || !EmployeeAccount.serverReady || EmployeeAccount.name != null) return
        model.clearMessage()
        clearErrors()
        val login = binding.login.text.toString().trim()
        val password = binding.password.text.toString()
        val name = binding.fullName.text.toString().trim()
        val code = InviteCode.fromManual(binding.code.text.toString())
        when {
            registration && code == null -> invalid(binding.codeLayout, R.string.account_missing_code)
            registration && name.isBlank() -> invalid(binding.nameLayout, R.string.account_missing_name)
            login.isBlank() -> invalid(binding.loginLayout, R.string.account_missing_login)
            password.isEmpty() -> invalid(binding.passwordLayout, R.string.account_missing_password)
            registration && password.codePointCount(0, password.length) < 10 ->
                invalid(binding.passwordLayout, R.string.account_password_short)
            else -> {
                WindowCompat.getInsetsController(window, binding.root).hide(WindowInsetsCompat.Type.ime())
                if (registration && code != null) model.register(code, name, login, password)
                else model.login(login, password)
            }
        }
    }

    companion object {
        const val RESULT_CONFIGURE_SERVER = Activity.RESULT_FIRST_USER
        private const val SCAN_SERVER = "invitation_scan_server"
    }
}
