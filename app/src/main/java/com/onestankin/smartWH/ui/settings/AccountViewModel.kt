package com.onestankin.smartWH.ui.settings

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.data.remote.EmployeeAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

data class AccountStatus(
    val busy: Boolean = false,
    @param:StringRes val messageId: Int = 0,
    val detail: String? = null,
)

class AccountViewModel : ViewModel() {
    private val current = MutableStateFlow(AccountStatus())
    val status = current.asStateFlow()

    fun codeScanned() {
        current.value = AccountStatus(messageId = R.string.account_scanned)
    }

    fun clearMessage() {
        if (!current.value.busy) current.value = AccountStatus()
    }

    fun register(code: String, name: String, login: String, password: String) {
        submit(R.string.account_register_unknown) { EmployeeAccount.register(code, name, login, password) }
    }

    fun login(login: String, password: String) {
        submit(R.string.account_network_error) { EmployeeAccount.login(login, password) }
    }

    fun logout() {
        submit(R.string.account_logout_local) { EmployeeAccount.logout() }
    }

    private fun submit(@StringRes networkError: Int, action: suspend () -> Unit) {
        if (current.value.busy) return
        current.value = AccountStatus(busy = true)
        viewModelScope.launch {
            current.value = try {
                action()
                AccountStatus()
            } catch (error: ApiException) {
                if (error.outcomeUnknown || error.code == "network_error" || networkError == R.string.account_logout_local ||
                    error.code == "invalid_session_response" && networkError == R.string.account_register_unknown
                ) {
                    AccountStatus(messageId = networkError)
                } else {
                    AccountStatus(detail = error.message)
                }
            } catch (_: IOException) {
                AccountStatus(messageId = networkError)
            }
        }
    }
}
