package com.example.fridgerecipeapp.database

import androidx.room.TypeConverter

/** Room 类型转换：List<String> 以不可见分隔符拼接存库 */
class Converters {

    @TypeConverter
    fun fromList(value: List<String>?): String = value?.joinToString(SEPARATOR) ?: ""

    @TypeConverter
    fun toList(value: String?): List<String> {
        if (value.isNullOrBlank()) return emptyList()
        return value.split(SEPARATOR).filter { it.isNotBlank() }
    }

    companion object {
        private const val SEPARATOR = "\u001F"
    }
}
