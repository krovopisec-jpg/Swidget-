package ru.schedule.widget

import java.time.LocalTime

/** Один урок. Время начала/конца хранится прямо в уроке, поэтому звонки можно менять по дням. */
data class Lesson(
    val number: Int,
    val subject: String,
    val room: String,
    val start: LocalTime,
    val end: LocalTime,
)

/** Расписание: ключ — номер дня недели по java.time (1 = понедельник ... 7 = воскресенье). */
data class ScheduleData(val days: Map<Int, List<Lesson>>) {
    fun lessons(dayValue: Int): List<Lesson> =
        (days[dayValue] ?: emptyList()).sortedBy { it.start }
}

data class AppSettings(
    /** id цветовой схемы, см. Palette.schemes */
    val schemeId: String = "ocean",
    /** 0 — как в системе, 1 — светлая, 2 — тёмная */
    val themeMode: Int = 0,
    /** Непрозрачность фона виджетов, 20..100 (%) */
    val opacity: Int = 100,
    /** Перемена от стольких минут считается «большой» */
    val bigBreakMin: Int = 20,
)

data class Snapshot(val schedule: ScheduleData, val settings: AppSettings)
