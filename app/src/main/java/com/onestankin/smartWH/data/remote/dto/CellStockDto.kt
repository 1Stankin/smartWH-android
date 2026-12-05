package com.onestankin.smartWH.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Ответ GET /cells/{address}/stock. */
data class CellStockDto(
    @SerializedName("address") val address: String = "",
    @SerializedName("total") val total: Int = 0,
    @SerializedName("rows") val rows: List<StockRowDto> = emptyList(),
)

data class StockRowDto(
    @SerializedName("sku") val sku: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("barcode") val barcode: String = "",
    @SerializedName("unit") val unit: String = "",
    @SerializedName("qty") val qty: Int = 0,
)
