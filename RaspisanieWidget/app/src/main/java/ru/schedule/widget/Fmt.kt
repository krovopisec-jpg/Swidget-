package ru.schedule.widget

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Русские подписи, склонения и цвета предметов. Без зависимостей от Android. */
object Fmt {
    private val HHMM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun hhmm(t: LocalTime): String = t.format(HHMM)
    fun range(a: LocalTime, b: LocalTime): String = "${hhmm(a)}–${hhmm(b)}"

    fun ordNom(n: Int): String = "$n-й"
    fun ordGen(n: Int): String = "$n-го"

    fun minutes(n: Int): String {
        val m100 = n % 100
        val m10 = n % 10
        val w = when {
            m100 in 11..14 -> "минут"
            m10 == 1 -> "минута"
            m10 in 2..4 -> "минуты"
            else -> "минут"
        }
        return "$n $w"
    }

    fun room(r: String): String = if (r.isBlank()) "" else "каб. ${r.trim()}"

    fun join(vararg parts: String): String = parts.filter { it.isNotBlank() }.joinToString(" · ")

    private val NAMES = arrayOf("", "понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье")
    private val IN = arrayOf("", "в понедельник", "во вторник", "в среду", "в четверг", "в пятницу", "в субботу", "в воскресенье")
    private val SHORT = arrayOf("", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

    fun dayName(d: Int): String = NAMES[d]
    fun dayShort(d: Int): String = SHORT[d]
    fun dayIn(d: Int): String = IN[d]

    /** «сегодня» / «завтра» / «в понедельник» */
    fun whenDay(date: LocalDate, today: LocalDate): String =
        when (date.toEpochDay() - today.toEpochDay()) {
            0L -> "сегодня"
            1L -> "завтра"
            else -> IN[date.dayOfWeek.value]
        }

    fun cap(s: String): String = if (s.isEmpty()) s else s.substring(0, 1).uppercase() + s.substring(1)
}

object Subjects {
    private data class Names(val full: String, val compact: String)

    private val names: Map<String, Names> = mapOf(
        "основы безопасности и защиты родины" to Names("Основы безопасности и защиты Родины", "ОБЗР"),
        "иностранный (английский) язык" to Names("Английский язык", "Английский язык"),
        "физическая культура" to Names("Физическая культура", "Физкультура"),
        "вероятность и статистика" to Names("Вероятность и статистика", "Вероятность и стат."),
        "группа россия-мои горизонты 13" to Names("Россия — мои горизонты", "Россия — мои горизонты"),
        "практикум по экономике" to Names("Практикум по экономике", "Экономика (практикум)"),
    )

    fun display(subject: String, compact: Boolean): String {
        val n = names[subject.trim().lowercase()] ?: return subject.trim()
        return if (compact) n.compact else n.full
    }

    private fun c(v: Long): Int = v.toInt()

    private val keywords: List<Pair<String, Int>> = listOf(
        "безопасн" to c(0xFF7A8B3C),
        "физическ" to c(0xFFF2762E),
        "физкульт" to c(0xFFF2762E),
        "физик" to c(0xFF00897B),
        "алгебр" to c(0xFF3D6BFF),
        "геометр" to c(0xFF00A3C4),
        "вероятност" to c(0xFF5C6BC0),
        "статистик" to c(0xFF5C6BC0),
        "биолог" to c(0xFF2E9E5B),
        "географ" to c(0xFF689F38),
        "хими" to c(0xFF6A1B9A),
        "истори" to c(0xFFB26A00),
        "русск" to c(0xFFE53935),
        "литератур" to c(0xFFAD1457),
        "музык" to c(0xFFEC407A),
        "иностран" to c(0xFF283593),
        "английск" to c(0xFF283593),
        "информат" to c(0xFF546E7A),
        "труд" to c(0xFF6D4C41),
        "технолог" to c(0xFF6D4C41),
        "экономик" to c(0xFFD08A00),
        "горизонт" to c(0xFF00838F),
    )

    private val fallback: IntArray = intArrayOf(
        c(0xFF3949AB), c(0xFF00796B), c(0xFFC0392B), c(0xFF8E24AA), c(0xFF558B2F), c(0xFFEF6C00),
    )

    /** Цвет предмета: по ключевым словам, иначе стабильно по хэшу названия. */
    fun color(subject: String): Int {
        val s = subject.lowercase()
        for ((k, col) in keywords) if (s.contains(k)) return col
        return fallback[(s.hashCode() and 0x7fffffff) % fallback.size]
    }
}
