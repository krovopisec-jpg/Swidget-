package ru.schedule.widget

import java.time.Duration
import java.time.ZonedDateTime

enum class Kind { LESSON, BREAK, BIG_BREAK, IDLE }

data class NextInfo(val label: String, val title: String, val detail: String)

/** millisLeft == null — уроки уже закончились, таймер не нужен. */
data class EndInfo(val text: String, val millisLeft: Long?)

/** Готовые подписи для всех виджетов и предпросмотра. accent == 0 — взять цвет из схемы/перемены. */
data class UiModel(
    val kind: Kind,
    val tag: String,
    val title: String,
    val titleShort: String,
    val line1Small: String,
    val line1Medium: String,
    val timerLabel: String?,
    val timerMillis: Long?,
    val progress: Float?,
    val accent: Int,
    val next: NextInfo?,
    val end: EndInfo?,
    val listCaption: String?,
    val listLessons: List<Lesson>,
    val currentIndex: Int,
    val breakAfterIndex: Int,
    val pastUpTo: Int,
    val bigBreakMin: Int,
) {
    companion object {
        private fun nextInfo(label: String, l: Lesson, whenText: String?): NextInfo =
            NextInfo(
                label,
                "${Fmt.ordNom(l.number)} · ${Subjects.display(l.subject, true)}",
                Fmt.join(Fmt.room(l.room), if (whenText == null) "" else "$whenText ${Fmt.hhmm(l.start)}"),
            )

        private fun lessonLine(l: Lesson): String =
            Fmt.join(Subjects.display(l.subject, true), Fmt.room(l.room))

        fun from(state: ScheduleState, now: ZonedDateTime, bigMin: Int): UiModel {
            fun left(to: ZonedDateTime): Long = Duration.between(now, to).toMillis().coerceAtLeast(0)

            return when (state) {
                is ScheduleState.InLesson -> {
                    val l = state.lessons[state.index]
                    val total = Duration.between(state.start, state.end).toMillis().coerceAtLeast(1)
                    val ms = left(state.end)
                    val nextLesson = state.lessons.getOrNull(state.index + 1)
                    val line = Fmt.join(Fmt.room(l.room), Fmt.range(l.start, l.end))
                    UiModel(
                        kind = Kind.LESSON,
                        tag = "${Fmt.ordNom(l.number)} урок",
                        title = Subjects.display(l.subject, false),
                        titleShort = Subjects.display(l.subject, true),
                        line1Small = line,
                        line1Medium = line,
                        timerLabel = "осталось",
                        timerMillis = ms,
                        progress = (1f - ms.toFloat() / total).coerceIn(0f, 1f),
                        accent = Subjects.color(l.subject),
                        next = if (nextLesson != null) nextInfo("Следующий урок", nextLesson, "в")
                        else NextInfo("Следующий урок", "Последний урок", "Дальше — свободное время"),
                        end = EndInfo("Конец уроков в ${Fmt.hhmm(state.dayEnd.toLocalTime())}", left(state.dayEnd)),
                        listCaption = null,
                        listLessons = state.lessons,
                        currentIndex = state.index,
                        breakAfterIndex = -1,
                        pastUpTo = state.index - 1,
                        bigBreakMin = bigMin,
                    )
                }

                is ScheduleState.InBreak -> {
                    val prev = state.lessons[state.afterIndex]
                    val nxt = state.lessons[state.afterIndex + 1]
                    val total = Duration.between(state.start, state.end).toMillis().coerceAtLeast(1)
                    val ms = left(state.end)
                    val lenMin = Duration.between(state.start, state.end).toMinutes().toInt()
                    UiModel(
                        kind = if (state.isBig) Kind.BIG_BREAK else Kind.BREAK,
                        tag = (if (state.isBig) "Большая перемена" else "Перемена") +
                            " после ${Fmt.ordGen(prev.number)} урока",
                        title = Fmt.minutes(lenMin),
                        titleShort = Fmt.minutes(lenMin),
                        line1Small = "Дальше: ${Fmt.ordNom(nxt.number)} урок · ${lessonLine(nxt)}",
                        line1Medium = Fmt.range(state.start.toLocalTime(), state.end.toLocalTime()),
                        timerLabel = "осталось",
                        timerMillis = ms,
                        progress = (1f - ms.toFloat() / total).coerceIn(0f, 1f),
                        accent = 0,
                        next = nextInfo("Следующий урок", nxt, "в"),
                        end = EndInfo("Конец уроков в ${Fmt.hhmm(state.dayEnd.toLocalTime())}", left(state.dayEnd)),
                        listCaption = null,
                        listLessons = state.lessons,
                        currentIndex = -1,
                        breakAfterIndex = state.afterIndex,
                        pastUpTo = state.afterIndex,
                        bigBreakMin = bigMin,
                    )
                }

                is ScheduleState.BeforeFirst -> {
                    val first = state.lessons.first()
                    UiModel(
                        kind = Kind.IDLE,
                        tag = "Сейчас не учебное время",
                        title = "Уроки ещё не начались",
                        titleShort = "Уроки ещё не начались",
                        line1Small = "${Fmt.ordNom(first.number)} урок в ${Fmt.hhmm(first.start)}: ${lessonLine(first)}",
                        line1Medium = "Уроки начнутся в ${Fmt.hhmm(first.start)}",
                        timerLabel = "Первый урок через",
                        timerMillis = left(state.firstStart),
                        progress = null,
                        accent = 0,
                        next = nextInfo("Первый урок", first, "в"),
                        end = EndInfo("Конец уроков в ${Fmt.hhmm(state.dayEnd.toLocalTime())}", left(state.dayEnd)),
                        listCaption = null,
                        listLessons = state.lessons,
                        currentIndex = -1,
                        breakAfterIndex = -1,
                        pastUpTo = -1,
                        bigBreakMin = bigMin,
                    )
                }

                is ScheduleState.AfterLast -> {
                    val today = state.date
                    val nd = state.nextDate
                    val first = state.nextLessons.firstOrNull()
                    val whenText = if (nd != null) Fmt.whenDay(nd, today) else ""
                    val smallLine = if (nd != null && first != null)
                        "Первый урок $whenText в ${Fmt.hhmm(first.start)}: ${lessonLine(first)}"
                    else "Ближайших учебных дней нет"
                    UiModel(
                        kind = Kind.IDLE,
                        tag = "Сейчас не учебное время",
                        title = "Уроки закончились",
                        titleShort = "Уроки закончились",
                        line1Small = smallLine,
                        line1Medium = "Закончились в ${Fmt.hhmm(state.dayEnd.toLocalTime())}",
                        timerLabel = null,
                        timerMillis = null,
                        progress = null,
                        accent = 0,
                        next = if (nd != null && first != null)
                            nextInfo("Первый урок $whenText", first, "в") else null,
                        end = null,
                        listCaption = if (nd != null) "Расписание: $whenText, ${Fmt.dayName(nd.dayOfWeek.value)}" else null,
                        listLessons = state.nextLessons,
                        currentIndex = -1,
                        breakAfterIndex = -1,
                        pastUpTo = -1,
                        bigBreakMin = bigMin,
                    )
                }

                is ScheduleState.NoLessons -> {
                    val nd = state.nextDate
                    val first = state.nextLessons.firstOrNull()
                    val whenText = if (nd != null) Fmt.whenDay(nd, state.date) else ""
                    val dayWord = if (nd != null) Fmt.dayName(nd.dayOfWeek.value) else ""
                    val smallLine = if (nd != null && first != null)
                        "Ближайший учебный день — $dayWord. Первый урок в ${Fmt.hhmm(first.start)}: ${lessonLine(first)}"
                    else "Ближайших учебных дней нет"
                    UiModel(
                        kind = Kind.IDLE,
                        tag = if (state.weekend) "Выходной" else "Сегодня без уроков",
                        title = "Уроков нет",
                        titleShort = "Уроков нет",
                        line1Small = smallLine,
                        line1Medium = if (nd != null) "Ближайший учебный день — $dayWord" else "Ближайших учебных дней нет",
                        timerLabel = null,
                        timerMillis = null,
                        progress = null,
                        accent = 0,
                        next = if (nd != null && first != null)
                            nextInfo("Ближайший урок: $dayWord", first, "в") else null,
                        end = null,
                        listCaption = if (nd != null) "Расписание: $whenText, $dayWord" else null,
                        listLessons = state.nextLessons,
                        currentIndex = -1,
                        breakAfterIndex = -1,
                        pastUpTo = -1,
                        bigBreakMin = bigMin,
                    )
                }
            }
        }
    }
}
