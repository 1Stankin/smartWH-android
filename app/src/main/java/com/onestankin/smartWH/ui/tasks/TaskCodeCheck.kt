package com.onestankin.smartWH.ui.tasks

internal class TaskCodeCheck {
    var verifiedCode: String? = null
        private set
    var rejected: Boolean = false
        private set

    fun invalidateVerification() {
        verifiedCode = null
    }

    fun reject() {
        rejected = true
        verifiedCode = null
    }

    fun accept(code: String) {
        rejected = false
        verifiedCode = code
    }

    fun skip() {
        rejected = false
        verifiedCode = null
    }

    fun allows(code: String?, required: Boolean): Boolean {
        if (rejected) return false
        return if (code.isNullOrEmpty()) !required else code == verifiedCode
    }
}
