package com.onestankin.smartWH.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Тело POST /tasks/{id}/confirm. */
data class ConfirmRequest(
    @SerializedName("actual_qty") val actualQty: Int,
    @SerializedName("scanned_code") val scannedCode: String? = null,
    @SerializedName("scanned_address") val scannedAddress: String? = null,
)

/** Ответ подтверждения. При повторе backend отдаёт ok=false и code=already_done. */
data class ConfirmResponse(
    @SerializedName("ok") val ok: Boolean = false,
    @SerializedName("task") val task: Long = 0,
    @SerializedName("type") val type: String = "",
    @SerializedName("moved") val moved: Int = 0,
    @SerializedName("product") val product: String = "",
    @SerializedName("code") val code: String = "",
    @SerializedName("message") val message: String = "",
)
