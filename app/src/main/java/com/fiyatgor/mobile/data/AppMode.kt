package com.fiyatgor.mobile.data

/** Tabletin çalışma modu: ürün fiyatı sorgulama veya müşteri puanı sorgulama. */
enum class AppMode(val key: String) {
    FIYAT("fiyat"),
    PUAN("puan");

    companion object {
        fun fromKey(key: String?): AppMode = entries.firstOrNull { it.key == key } ?: FIYAT
    }
}
