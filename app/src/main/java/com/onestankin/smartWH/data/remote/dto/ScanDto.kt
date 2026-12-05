package com.onestankin.smartWH.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ScanRequest(
    @SerializedName("scanned_code") val code: String,
)

data class ScanResponse(
    val ok: Boolean = false,
    val match: Boolean = false,
    val product: ScannedProductDto? = null,
    val code: String = "",
    val message: String = "",
)

data class ScannedProductDto(
    val sku: String = "",
    val name: String = "",
)
