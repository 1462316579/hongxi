package com.example.myandroidapp.data.reading

import android.content.Context
import java.io.File
import java.security.MessageDigest

object ReadingStore {
    private fun prefs(context: Context) = context.getSharedPreferences("reading_store", Context.MODE_PRIVATE)

    fun saveProgress(context: Context, key: String, chapterIndex: Int, offset: Int) {
        prefs(context).edit()
            .putInt("${key}_chapter", chapterIndex)
            .putInt("${key}_offset", offset)
            .apply()
    }

    fun getChapterIndex(context: Context, key: String): Int = prefs(context).getInt("${key}_chapter", 0)
    fun getOffset(context: Context, key: String): Int = prefs(context).getInt("${key}_offset", 0)

    fun cacheFile(context: Context, type: String, id: Int, chapterId: Int): File {
        val dir = File(context.cacheDir, "reading/$type/$id")
        dir.mkdirs()
        return File(dir, "$chapterId.txt")
    }

    fun readCache(context: Context, type: String, id: Int, chapterId: Int): String? {
        val f = cacheFile(context, type, id, chapterId)
        return if (f.exists()) f.readText() else null
    }

    fun writeCache(context: Context, type: String, id: Int, chapterId: Int, content: String) {
        runCatching { cacheFile(context, type, id, chapterId).writeText(content) }
    }

    fun key(type: String, id: Int) = "${type}_$id"

    // Reader UI settings
    fun getFontScale(context: Context, type: String): Float = prefs(context).getFloat("${type}_font_scale", 1.0f)
    fun setFontScale(context: Context, type: String, value: Float) { prefs(context).edit().putFloat("${type}_font_scale", value).apply() }

    fun getBrightness(context: Context, type: String): Float = prefs(context).getFloat("${type}_brightness", 1.0f)
    fun setBrightness(context: Context, type: String, value: Float) { prefs(context).edit().putFloat("${type}_brightness", value).apply() }

    fun getMode(context: Context, type: String, default: String): String = prefs(context).getString("${type}_mode", default) ?: default
    fun setMode(context: Context, type: String, value: String) { prefs(context).edit().putString("${type}_mode", value).apply() }
}
