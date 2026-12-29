package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** 多课表档案：用于学期切换 / 主修与辅修/考研备考等独立课表一键切换。 */
data class TimetableProfile(
    val id: String,
    val name: String,
    val courseCount: Int,
    val updatedAt: Long,
    val builtIn: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("course_count", courseCount).put("updated_at", updatedAt).put("built_in", builtIn)
    companion object {
        fun fromJson(o: JSONObject) = TimetableProfile(
            id = o.optString("id"), name = o.optString("name"),
            courseCount = o.optInt("course_count", 0), updatedAt = o.optLong("updated_at", 0L),
            builtIn = o.optBoolean("built_in", false),
        )
    }
}

enum class TimetableStyle(val label: String) {
    TIMELINE("时间流"),
    COMPACT("紧凑"),
    WEEK_GRID("周网格"),
}

class TimetableProfileStore(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun list(): List<TimetableProfile> {
        val arr = runCatching { JSONArray(prefs.getString("profiles", "[]")) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { runCatching { TimetableProfile.fromJson(it) }.getOrNull() } }
            .sortedByDescending { it.updatedAt }
    }

    fun activeId(): String = prefs.getString("active", "default") ?: "default"

    fun activeName(): String = list().firstOrNull { it.id == activeId() }?.name ?: "当前课表"

    /** 保存当前课表为档案（若当前处于默认课表且尚无同名档案，则纳入当前状态）。 */
    fun create(name: String, courses: List<Course>): TimetableProfile {
        val clean = name.trim().ifBlank { "课表 ${list().size + 1}" }.take(24)
        val profile = TimetableProfile(UUID.randomUUID().toString(), clean, courses.size, System.currentTimeMillis())
        val profiles = list().filterNot { it.name == clean } + profile
        writeProfiles(profiles)
        writeCourses(profile.id, courses)
        prefs.edit().putString("active", profile.id).apply()
        return profile
    }

    /** 将当前课表覆盖写入指定档案（先切换档案后再同步时使用）。 */
    fun update(id: String, courses: List<Course>) {
        val profiles = list().map {
            if (it.id == id) it.copy(courseCount = courses.size, updatedAt = System.currentTimeMillis()) else it
        }
        writeProfiles(profiles)
        writeCourses(id, courses)
    }

    fun rename(id: String, newName: String) {
        val clean = newName.trim().take(24)
        if (clean.isBlank()) return
        writeProfiles(list().map { if (it.id == id) it.copy(name = clean, updatedAt = System.currentTimeMillis()) else it })
    }

    fun remove(id: String) {
        prefs.edit().remove("courses_$id").apply()
        writeProfiles(list().filterNot { it.id == id })
        if (activeId() == id) prefs.edit().putString("active", DEFAULT_ID).apply()
    }

    fun courses(id: String): List<Course>? {
        val raw = prefs.getString("courses_$id", null) ?: return null
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return null
        return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { runCatching { Course.fromJson(it) }.getOrNull() } }
    }

    fun activate(id: String, currentCourses: List<Course>): List<Course>? {
        if (id == DEFAULT_ID) {
            prefs.edit().putString("active", DEFAULT_ID).apply()
            return null
        }
        val loaded = courses(id) ?: return null
        if (activeId() == DEFAULT_ID) {
            // 首次切入档案前，把当前默认课表保存为内置档案，方便随时切回。
            writeCourses(DEFAULT_ID, currentCourses)
            if (list().none { it.id == DEFAULT_ID }) {
                writeProfiles(list() + TimetableProfile(DEFAULT_ID, "默认课表", currentCourses.size, System.currentTimeMillis(), true))
            }
        }
        prefs.edit().putString("active", id).apply()
        return loaded
    }

    fun activateDefault(): List<Course>? {
        val loaded = courses(DEFAULT_ID)
        prefs.edit().putString("active", DEFAULT_ID).apply()
        return loaded
    }

    private fun writeProfiles(profiles: List<TimetableProfile>) {
        val arr = JSONArray()
        profiles.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("profiles", arr.toString()).apply()
    }

    private fun writeCourses(id: String, courses: List<Course>) {
        val arr = JSONArray()
        courses.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("courses_$id", arr.toString()).apply()
    }

    companion object {
        const val PREF = "timetable_profiles_v224"
        const val DEFAULT_ID = "default"

        fun style(context: Context): TimetableStyle {
            val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("style", TimetableStyle.TIMELINE.name)
            return runCatching { TimetableStyle.valueOf(raw ?: "") }.getOrDefault(TimetableStyle.TIMELINE)
        }

        fun setStyle(context: Context, style: TimetableStyle) {
            context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("style", style.name).apply()
        }
    }
}
