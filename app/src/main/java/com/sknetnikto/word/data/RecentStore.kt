package com.sknetnikto.word.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object RecentStore {

    private const val PREFS_NAME = "recent_docs"
    private const val KEY = "items"
    private const val LIMIT = 12

    data class Entry(val uri: String, val name: String, val time: Long)

    fun read(context: Context): List<Entry> {
        val raw = prefs(context).getString(KEY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                val uri = obj.optString("uri")
                if (uri.isEmpty()) null else Entry(uri, obj.optString("name"), obj.optLong("time"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun add(context: Context, uri: String, name: String) {
        val updated = listOf(Entry(uri, name, System.currentTimeMillis())) +
            read(context).filterNot { it.uri == uri }
        write(context, updated.take(LIMIT))
    }

    fun remove(context: Context, uri: String) {
        write(context, read(context).filterNot { it.uri == uri })
    }

    private fun write(context: Context, items: List<Entry>) {
        val array = JSONArray()
        for (item in items) {
            array.put(
                JSONObject()
                    .put("uri", item.uri)
                    .put("name", item.name)
                    .put("time", item.time)
            )
        }
        prefs(context).edit().putString(KEY, array.toString()).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
