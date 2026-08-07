package com.velocity.core.data.local

import androidx.room.TypeConverter
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class RoomConverters {
    private val json = Json

    @TypeConverter
    fun stringsToJson(value: List<String>): String = json.encodeToString(value)

    @TypeConverter
    fun jsonToStrings(value: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(value) }.getOrDefault(emptyList())

    @TypeConverter
    fun intsToJson(value: List<Int>): String = json.encodeToString(value)

    @TypeConverter
    fun jsonToInts(value: String): List<Int> =
        runCatching { json.decodeFromString<List<Int>>(value) }.getOrDefault(emptyList())
}
