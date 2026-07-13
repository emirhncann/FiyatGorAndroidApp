package com.fiyatgor.mobile.data.models

import com.google.gson.annotations.SerializedName

data class ParamEntry(
    @SerializedName("name") val name: String = "",
    @SerializedName("value") val value: String = "",
)

object ParamEntryValidator {
    private val NAME_REGEX = Regex("^[a-zA-Z0-9_]+$")

    fun isValidName(name: String): Boolean = name.isNotBlank() && NAME_REGEX.matches(name)

    fun nameError(name: String): String? = when {
        name.isBlank() -> null
        isValidName(name) -> null
        else -> "Sadece harf, rakam ve alt çizgi (_) kullanılabilir"
    }
}
