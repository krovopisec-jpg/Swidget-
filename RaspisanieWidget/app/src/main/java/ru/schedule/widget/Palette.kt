package ru.schedule.widget

/** Цветовые схемы виджетов. Без зависимостей от Android. */
object Palette {
    data class Scheme(
        val id: String,
        val title: String,
        val lightA: Int,
        val lightB: Int,
        val darkA: Int,
        val darkB: Int,
        val accent: Int,
    )

    data class Look(
        val bgA: Int,
        val bgB: Int,
        val text: Int,
        val textSecondary: Int,
        val accent: Int,
        val panelAlpha: Int,
        /** непрозрачность фона 0..255 */
        val alpha: Int,
        val dark: Boolean,
    )

    private fun c(v: Long): Int = v.toInt()

    val schemes: List<Scheme> = listOf(
        Scheme("ocean", "Океан", c(0xFFEAF2FF), c(0xFFBCD4FF), c(0xFF1B2C4A), c(0xFF0C1626), c(0xFF3D6BFF)),
        Scheme("forest", "Лес", c(0xFFE8F7EE), c(0xFFBFE6CC), c(0xFF163024), c(0xFF0A1911), c(0xFF2E9E5B)),
        Scheme("violet", "Сирень", c(0xFFF1EAFF), c(0xFFD3C2FF), c(0xFF2A1C47), c(0xFF140D25), c(0xFF7B5CFA)),
        Scheme("sunset", "Закат", c(0xFFFFEEE4), c(0xFFFFCDB8), c(0xFF40211C), c(0xFF210F0C), c(0xFFFF7A45)),
        Scheme("graphite", "Графит", c(0xFFF2F3F5), c(0xFFD5D9E0), c(0xFF25292E), c(0xFF111315), c(0xFF6B7686)),
    )

    fun scheme(id: String): Scheme = schemes.firstOrNull { it.id == id } ?: schemes.first()

    private const val TEAL = 0xFF14B8A6
    private const val AMBER = 0xFFF59E0B

    fun look(s: AppSettings, dark: Boolean, kind: Kind): Look {
        val sch = scheme(s.schemeId)
        val alpha = s.opacity.coerceIn(20, 100) * 255 / 100
        val text = if (dark) c(0xFFF4F6FA) else c(0xFF14213D)
        val sec = if (dark) c(0xFFB4BDCC) else c(0xFF48546B)
        val panel = if (dark) 40 else 30
        return when (kind) {
            // Перемена — отдельный «мятный» стиль, большая перемена — «янтарный»
            Kind.BREAK -> Look(
                if (dark) c(0xFF11332F) else c(0xFFE3F8F4),
                if (dark) c(0xFF08191A) else c(0xFFB6EBE2),
                text, sec, c(TEAL), panel, alpha, dark,
            )
            Kind.BIG_BREAK -> Look(
                if (dark) c(0xFF3A2C0E) else c(0xFFFFF3DB),
                if (dark) c(0xFF1F1706) else c(0xFFFFD98A),
                text, sec, c(AMBER), panel, alpha, dark,
            )
            else -> Look(
                if (dark) sch.darkA else sch.lightA,
                if (dark) sch.darkB else sch.lightB,
                text, sec, sch.accent, panel, alpha, dark,
            )
        }
    }
}
