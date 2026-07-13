package com.fiyatgor.mobile.data

import com.fiyatgor.mobile.data.models.ParamEntry
import org.json.JSONArray
import org.json.JSONObject

internal object ExtraParamsStorage {

    fun toJson(params: List<ParamEntry>): String {
        val array = JSONArray()
        params.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("name", entry.name)
                    put("value", entry.value)
                },
            )
        }
        return array.toString()
    }

    fun fromJson(json: String): List<ParamEntry> {
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        ParamEntry(
                            name = obj.optString("name", ""),
                            value = obj.optString("value", ""),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
