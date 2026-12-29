package com.fiyatgor.mobile.data

import com.fiyatgor.mobile.data.models.ParamEntry
import com.fiyatgor.mobile.data.models.ParamEntryValidator

object PriceQueryBuilder {
    fun build(barcode: String, extraParams: List<ParamEntry>, mode: AppMode = AppMode.FIYAT): Map<String, String> {
        val params = linkedMapOf("barcode" to barcode)
        params.putAll(buildExtraOnly(extraParams))
        // "mode" ayrılmış anahtar: kullanıcı ekstra parametresi ezemesin.
        params.remove("mode")
        if (mode == AppMode.PUAN) params["mode"] = "puan"
        return params
    }

    fun buildExtraOnly(extraParams: List<ParamEntry>): Map<String, String> {
        val params = linkedMapOf<String, String>()
        extraParams
            .filter { it.name.isNotBlank() && it.value.isNotBlank() && ParamEntryValidator.isValidName(it.name) }
            .forEach { params[it.name] = it.value }
        return params
    }
}
