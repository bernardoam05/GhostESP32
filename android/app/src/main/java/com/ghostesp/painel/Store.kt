package com.ghostesp.painel

import android.content.Context

/** Persistência simples (SharedPreferences) para histórico e favoritos. */
class Store(context: Context) {
    private val sp = context.getSharedPreferences("ghostesp_painel", Context.MODE_PRIVATE)

    fun loadHistory(): List<String> = read(KEY_HISTORY)
    fun saveHistory(v: List<String>) = write(KEY_HISTORY, v)

    fun loadFavorites(): List<String> = read(KEY_FAVORITES)
    fun saveFavorites(v: List<String>) = write(KEY_FAVORITES, v)

    private fun read(key: String): List<String> =
        sp.getString(key, "").orEmpty().split("\n").filter { it.isNotBlank() }

    private fun write(key: String, v: List<String>) {
        sp.edit().putString(key, v.joinToString("\n")).apply()
    }

    private companion object {
        const val KEY_HISTORY = "history"
        const val KEY_FAVORITES = "favorites"
    }
}
