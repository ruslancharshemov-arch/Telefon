package ru.example.phonedirectory

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object ContactStore {
    private const val FILE_NAME = "contacts.json"

    private val keys = listOf(
        "lastName", "firstName", "patronymic",
        "phone1", "phone2", "phone3", "phone4", "phone5",
        "settlement", "street", "house"
    )

    fun load(context: Context): List<Contact> {
        return runCatching {
            val file = File(context.filesDir, FILE_NAME)
            if (!file.exists()) return emptyList()
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { i ->
                val obj = array.getJSONObject(i)
                val values = keys.map { obj.optString(it, "") }
                contactFrom(obj.optLong("id", 0L), values)
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, contacts: List<Contact>) {
        runCatching {
            val array = JSONArray()
            contacts.forEach { c ->
                val obj = JSONObject()
                obj.put("id", c.id)
                c.toList().forEachIndexed { i, value -> obj.put(keys[i], value) }
                array.put(obj)
            }
            File(context.filesDir, FILE_NAME).writeText(array.toString())
        }
    }
}
