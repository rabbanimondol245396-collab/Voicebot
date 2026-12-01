package com.example.data

import androidx.room.TypeConverter
import com.example.model.ProductSize
import org.json.JSONArray
import org.json.JSONObject

class Converters {
    @TypeConverter
    fun fromProductSizeList(sizes: List<ProductSize>?): String {
        if (sizes.isNullOrEmpty()) return "[]"
        val jsonArray = JSONArray()
        for (size in sizes) {
            val obj = JSONObject()
            obj.put("sizeLabel", size.sizeLabel)
            obj.put("price", size.price)
            obj.put("stockCount", size.stockCount)
            jsonArray.put(obj)
        }
        return jsonArray.toString()
    }

    @TypeConverter
    fun toProductSizeList(data: String?): List<ProductSize> {
        if (data.isNullOrEmpty()) return emptyList()
        val list = mutableListOf<ProductSize>()
        try {
            val jsonArray = JSONArray(data)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(
                    ProductSize(
                        sizeLabel = obj.optString("sizeLabel", ""),
                        price = obj.optDouble("price", 0.0),
                        stockCount = obj.optInt("stockCount", 0)
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    @TypeConverter
    fun fromStringList(strings: List<String>?): String {
        if (strings.isNullOrEmpty()) return ""
        return strings.joinToString(separator = "|||")
    }

    @TypeConverter
    fun toStringList(data: String?): List<String> {
        if (data.isNullOrEmpty()) return emptyList()
        return data.split("|||").filter { it.isNotBlank() }
    }
}
