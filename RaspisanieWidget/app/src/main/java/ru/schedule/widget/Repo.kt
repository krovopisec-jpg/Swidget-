package ru.schedule.widget

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime

private val Context.scheduleStore by preferencesDataStore(name = "schedule_widget")

/** Локальное хранилище (DataStore). Всё работает офлайн. */
object Repo {
    private val KEY_SCHEDULE = stringPreferencesKey("schedule_json")
    private val KEY_SETTINGS = stringPreferencesKey("settings_json")

    private fun decode(p: Preferences): Snapshot {
        val schedule = p[KEY_SCHEDULE]
            ?.let { runCatching { Codec.decodeSchedule(it) }.getOrNull() }
            ?: DefaultSchedule.data()
        val settings = p[KEY_SETTINGS]
            ?.let { runCatching { Codec.decodeSettings(it) }.getOrNull() }
            ?: AppSettings()
        return Snapshot(schedule, settings)
    }

    fun flow(ctx: Context): Flow<Snapshot> =
        ctx.applicationContext.scheduleStore.data.map { decode(it) }

    /** Синхронное чтение — для виджетов и приемников (данных мало, это быстро). */
    fun load(ctx: Context): Snapshot = runBlocking {
        decode(ctx.applicationContext.scheduleStore.data.first())
    }

    suspend fun saveSchedule(ctx: Context, data: ScheduleData) {
        ctx.applicationContext.scheduleStore.edit { it[KEY_SCHEDULE] = Codec.encodeSchedule(data) }
        refresh(ctx)
    }

    suspend fun saveSettings(ctx: Context, settings: AppSettings) {
        ctx.applicationContext.scheduleStore.edit { it[KEY_SETTINGS] = Codec.encodeSettings(settings) }
        refresh(ctx)
    }

    suspend fun resetSchedule(ctx: Context) = saveSchedule(ctx, DefaultSchedule.data())

    private fun refresh(ctx: Context) {
        WidgetUpdater.updateAll(ctx)
        Scheduler.scheduleNext(ctx)
    }
}

internal object Codec {
    fun encodeSchedule(d: ScheduleData): String {
        val root = JSONObject()
        val days = JSONObject()
        for (day in 1..7) {
            val arr = JSONArray()
            for (l in d.lessons(day)) {
                arr.put(
                    JSONObject()
                        .put("n", l.number)
                        .put("s", l.subject)
                        .put("r", l.room)
                        .put("st", l.start.toString())
                        .put("en", l.end.toString())
                )
            }
            days.put(day.toString(), arr)
        }
        root.put("days", days)
        return root.toString()
    }

    fun decodeSchedule(s: String): ScheduleData {
        val days = JSONObject(s).getJSONObject("days")
        val map = HashMap<Int, List<Lesson>>()
        for (day in 1..7) {
            val arr = days.optJSONArray(day.toString()) ?: JSONArray()
            val list = ArrayList<Lesson>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    Lesson(
                        o.getInt("n"),
                        o.getString("s"),
                        o.optString("r", ""),
                        LocalTime.parse(o.getString("st")),
                        LocalTime.parse(o.getString("en")),
                    )
                )
            }
            map[day] = list
        }
        return ScheduleData(map)
    }

    fun encodeSettings(s: AppSettings): String =
        JSONObject()
            .put("scheme", s.schemeId)
            .put("theme", s.themeMode)
            .put("opacity", s.opacity)
            .put("bigBreak", s.bigBreakMin)
            .toString()

    fun decodeSettings(s: String): AppSettings {
        val o = JSONObject(s)
        val d = AppSettings()
        return AppSettings(
            schemeId = o.optString("scheme", d.schemeId),
            themeMode = o.optInt("theme", d.themeMode),
            opacity = o.optInt("opacity", d.opacity).coerceIn(20, 100),
            bigBreakMin = o.optInt("bigBreak", d.bigBreakMin).coerceIn(5, 60),
        )
    }
}
