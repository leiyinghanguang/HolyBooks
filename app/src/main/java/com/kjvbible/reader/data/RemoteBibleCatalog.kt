package com.kjvbible.reader.data

import android.content.Context
import org.json.JSONObject

data class RemoteBibleVersion(
    val code: String,
    val name: String,
    val language: String,
    val languageTag: String,
    val scope: String,
    val notes: String,
    val url: String,
)

class RemoteBibleCatalog(context: Context) {
    val versions: List<RemoteBibleVersion>
    val commit: String

    init {
        val root = context.assets.open("remote_bible_catalog.json").bufferedReader().use {
            JSONObject(it.readText())
        }
        commit = root.getString("commit")
        val items = root.getJSONArray("versions")
        versions = List(items.length()) { index ->
            val item = items.getJSONObject(index)
            RemoteBibleVersion(
                code = item.getString("code"),
                name = item.getString("name"),
                language = item.getString("language"),
                languageTag = item.getString("languageTag"),
                scope = item.getString("scope"),
                notes = item.optString("notes"),
                url = item.getString("url"),
            )
        }
    }

    fun matches(version: RemoteBibleVersion, query: String): Boolean {
        val needle = query.trim()
        if (needle.isEmpty()) return true
        return listOf(version.name, version.language, version.code).any { it.contains(needle, ignoreCase = true) }
    }
}
