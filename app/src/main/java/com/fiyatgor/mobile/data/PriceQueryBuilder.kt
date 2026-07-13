package com.fiyatgor.mobile.data

import com.fiyatgor.mobile.data.models.ParamEntry
import com.fiyatgor.mobile.data.models.ParamEntryValidator

object PriceQueryBuilder {
    fun build(barcode: String, extraParams: List<ParamEntry>): Map<String, String> {
        val params = linkedMapOf("barcode" to barcode)
        extraParams
            .filter { it.name.isNotBlank() && it.value.isNotBlank() && ParamEntryValidator.isValidName(it.name) }
            .forEach { params[it.name] = it.value }
        return params
    }
}
