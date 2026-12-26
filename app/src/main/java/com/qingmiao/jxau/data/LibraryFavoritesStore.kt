package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONArray

/** 图书馆「找书清单」本地存储（仅图书公开信息，不含任何账号凭据）。 */
class LibraryFavoritesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): List<LibraryBook> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_ITEMS, "[]").orEmpty())
        (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(LibraryBook::fromJson) }
            .filter { it.recordId.isNotBlank() }
            .distinctBy { it.recordId }
    }.getOrDefault(emptyList())

    fun toggle(book: LibraryBook): Pair<List<LibraryBook>, Boolean> {
        val current = load()
        val exists = current.any { it.recordId == book.recordId }
        val next = if (exists) current.filterNot { it.recordId == book.recordId } else listOf(book) + current
        val trimmed = next.take(MAX_ITEMS)
        prefs.edit().putString(KEY_ITEMS, JSONArray(trimmed.map { it.toJson() }).toString()).apply()
        return trimmed to !exists
    }

    fun clear() {
        prefs.edit().remove(KEY_ITEMS).apply()
    }

    companion object {
        private const val PREFS = "library_favorites"
        private const val KEY_ITEMS = "items_v1"
        const val MAX_ITEMS = 100
    }
}
