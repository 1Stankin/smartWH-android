package com.onestankin.smartWH.data.model

enum class WorkMode(val apiValue: String) {
    RECEIVING("receiving"),
    PLACEMENT("placement"),
    SHIPPING("shipping");

    companion object {
        fun fromApi(value: String): WorkMode =
            entries.firstOrNull { it.apiValue == value } ?: RECEIVING
    }
}
