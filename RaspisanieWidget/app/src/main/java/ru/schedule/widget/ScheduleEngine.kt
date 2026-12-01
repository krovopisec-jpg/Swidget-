package ru.schedule.widget

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Что сейчас происходит у школьника. Все времена — по Москве. */
sealed class ScheduleState {
    abstract val date: LocalDate

    data class InLesson(
        override val date: LocalDate,
        val lessons: List<Lesson>,
        val index: Int,
        val start: ZonedDateTime,
        val end: ZonedDateTime,
        val dayEnd: ZonedDateTime,
    ) : ScheduleState()

    data class InBreak(
        override val date: LocalDate,
        val lessons: List<Lesson>,
        /** перемена идёт после урока с этим индексом */
        val afterIndex: Int,
        val start: ZonedDateTime,
        val end: ZonedDateTime,
        val isBig: Boolean,
        val dayEnd: ZonedDateTime,
    ) : ScheduleState()

    data class BeforeFirst(
        override val date: LocalDate,
        val lessons: List<Lesson>,
        val firstStart: ZonedDateTime,
        val dayEnd: ZonedDateTime,
    ) : ScheduleState()

    data class AfterLast(
        override val date: LocalDate,
        val lessons: List<Lesson>,
        val dayEnd: ZonedDateTime,
        val nextDate: LocalDate?,
        val nextLessons: List<Lesson>,
    ) : ScheduleState()

    data class NoLessons(
        override val date: LocalDate,
        val weekend: Boolean,
        val nextDate: LocalDate?,
        val nextLessons: List<Lesson>,
    ) : ScheduleState()
}

object ScheduleEngine {
    /** Время всегда считается по Москве, независимо от часового пояса телефона. */
    val ZONE: ZoneId = ZoneId.of("Europe/Moscow")

    fun now(): ZonedDateTime = ZonedDateTime.now(ZONE)

    private fun at(date: LocalDate, t: LocalTime): ZonedDateTime = ZonedDateTime.of(date, t, ZONE)

    fun nextSchoolDay(data: ScheduleData, from: LocalDate): Pair<LocalDate, List<Lesson>>? {
        for (i in 1..7) {
            val d = from.plusDays(i.toLong())
            val ls = data.lessons(d.dayOfWeek.value)
            if (ls.isNotEmpty()) return d to ls
        }
        return null
    }

    fun stateAt(data: ScheduleData, now: ZonedDateTime, bigBreakMin: Int): ScheduleState {
        val date = now.toLocalDate()
        val lessons = data.lessons(date.dayOfWeek.value)

        if (lessons.isEmpty()) {
            val next = nextSchoolDay(data, date)
            return ScheduleState.NoLessons(
                date, date.dayOfWeek.value >= 6, next?.first, next?.second ?: emptyList()
            )
        }

        val dayEnd = at(date, lessons.maxOf { it.end })
        val firstStart = at(date, lessons.first().start)

        if (now.isBefore(firstStart)) {
            return ScheduleState.BeforeFirst(date, lessons, firstStart, dayEnd)
        }
        if (!now.isBefore(dayEnd)) {
            return afterLast(data, date, lessons, dayEnd)
        }

        for (i in lessons.indices) {
            val s = at(date, lessons[i].start)
            val e = at(date, lessons[i].end)
            if (!now.isBefore(s) && now.isBefore(e)) {
                return ScheduleState.InLesson(date, lessons, i, s, e, dayEnd)
            }
            if (i < lessons.lastIndex) {
                val ns = at(date, lessons[i + 1].start)
                if (!now.isBefore(e) && now.isBefore(ns)) {
                    val len = Duration.between(e, ns).toMinutes().toInt()
                    return ScheduleState.InBreak(date, lessons, i, e, ns, len >= bigBreakMin, dayEnd)
                }
            }
        }
        return afterLast(data, date, lessons, dayEnd)
    }

    private fun afterLast(
        data: ScheduleData, date: LocalDate, lessons: List<Lesson>, dayEnd: ZonedDateTime,
    ): ScheduleState {
        val next = nextSchoolDay(data, date)
        return ScheduleState.AfterLast(date, lessons, dayEnd, next?.first, next?.second ?: emptyList())
    }

    /**
     * Когда в следующий раз надо обновить виджеты: ближайшая граница урока/перемены/полуночи.
     * Пока идёт урок или перемена — ещё и каждую минуту (для полосы прогресса),
     * в остальное время — раз в 15 минут (подхватывает смену темы и т.п.).
     */
    fun nextTrigger(data: ScheduleData, now: ZonedDateTime, bigBreakMin: Int): Instant {
        val nowI = now.toInstant()
        var boundary: Instant? = null
        fun consider(z: ZonedDateTime) {
            val i = z.toInstant()
            if (i.isAfter(nowI) && (boundary == null || i.isBefore(boundary))) boundary = i
        }
        val today = now.toLocalDate()
        for (d in 0..8) {
            val date = today.plusDays(d.toLong())
            consider(date.plusDays(1).atStartOfDay(ZONE))
            for (l in data.lessons(date.dayOfWeek.value)) {
                consider(at(date, l.start))
                consider(at(date, l.end))
            }
        }
        val periodic = when (stateAt(data, now, bigBreakMin)) {
            is ScheduleState.InLesson, is ScheduleState.InBreak ->
                now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1).toInstant()
            else -> now.plusMinutes(15).toInstant()
        }
        val b = boundary
        return if (b != null && b.isBefore(periodic)) b else periodic
    }
}
