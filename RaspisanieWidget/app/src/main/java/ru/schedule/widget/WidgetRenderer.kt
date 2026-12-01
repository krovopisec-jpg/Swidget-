package ru.schedule.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.time.Duration
import java.time.ZonedDateTime

enum class WidgetSize { SMALL, MEDIUM, LARGE }

/**
 * Рисует виджеты через RemoteViews. Тот же код используется для предпросмотра внутри приложения,
 * поэтому то, что видно в приложении, один в один совпадает с виджетом на главном экране.
 */
object WidgetRenderer {

    private const val WHITE = -1 // 0xFFFFFFFF

    fun isDark(ctx: Context, s: AppSettings): Boolean = when (s.themeMode) {
        1 -> false
        2 -> true
        else -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

    fun build(
        ctx: Context,
        size: WidgetSize,
        wDp: Int,
        hDp: Int,
        snap: Snapshot,
        now: ZonedDateTime,
    ): RemoteViews {
        val settings = snap.settings
        val state = ScheduleEngine.stateAt(snap.schedule, now, settings.bigBreakMin)
        val m = UiModel.from(state, now, settings.bigBreakMin)
        val dark = isDark(ctx, settings)
        val look = Palette.look(settings, dark, m.kind)
        val accent = if (m.accent != 0) m.accent else look.accent

        val layout = when (size) {
            WidgetSize.SMALL -> R.layout.widget_small
            WidgetSize.MEDIUM -> R.layout.widget_medium
            WidgetSize.LARGE -> R.layout.widget_large
        }
        val rv = RemoteViews(ctx.packageName, layout)

        // Фон: сплошной слой + градиентный слой (цвет A -> цвет B), оба с общей прозрачностью
        tint(rv, R.id.bg1, look.bgA, look.alpha)
        tint(rv, R.id.bg2, look.bgB, look.alpha)
        rv.setOnClickPendingIntent(R.id.root, openAppIntent(ctx))

        when (size) {
            WidgetSize.SMALL -> small(rv, m, look, accent, wDp, hDp)
            WidgetSize.MEDIUM -> medium(rv, m, look, accent, wDp, hDp)
            WidgetSize.LARGE -> large(ctx, rv, m, look, accent, snap.settings, dark, wDp, hDp)
        }
        return rv
    }

    // ───────────────────────── маленький ─────────────────────────

    private fun small(rv: RemoteViews, m: UiModel, look: Palette.Look, accent: Int, wDp: Int, hDp: Int) {
        val titleSp = when {
            hDp >= 150 && wDp >= 140 -> 22f
            wDp >= 120 -> 18f
            else -> 16f
        }
        txt(rv, R.id.tag, m.tag, tagColor(m, look, accent), 12f)
        txt(rv, R.id.title, m.titleShort, look.text, titleSp)
        val showLine1 = hDp >= 130 || m.timerMillis == null
        vis(rv, R.id.line1, showLine1)
        txt(rv, R.id.line1, m.line1Small, look.textSecondary, 12f)
        timerBlock(rv, m, look, accent, 11f, if (hDp >= 150) 26f else 22f)
    }

    // ───────────────────────── средний ─────────────────────────

    private fun medium(rv: RemoteViews, m: UiModel, look: Palette.Look, accent: Int, wDp: Int, hDp: Int) {
        txt(rv, R.id.tag, m.tag, tagColor(m, look, accent), 12f)
        txt(rv, R.id.title, m.title, look.text, if (hDp >= 140) 20f else 17f)
        vis(rv, R.id.line1, hDp >= 135 || m.timerMillis == null)
        txt(rv, R.id.line1, m.line1Medium, look.textSecondary, 12f)
        timerBlock(rv, m, look, accent, 11f, 22f)

        val next = m.next
        val showNext = wDp >= 210 && next != null
        vis(rv, R.id.nextbox, showNext)
        if (showNext && next != null) {
            tint(rv, R.id.nb_bg, look.text, look.panelAlpha)
            txt(rv, R.id.next_label, next.label, look.textSecondary, 10f)
            txt(rv, R.id.next_title, next.title, look.text, 14f)
            txt(rv, R.id.next_detail, next.detail, look.textSecondary, 11f)
        }

        footer(rv, m, look)
    }

    // ───────────────────────── большой ─────────────────────────

    private fun large(
        ctx: Context, rv: RemoteViews, m: UiModel, look: Palette.Look, accent: Int,
        settings: AppSettings, dark: Boolean, wDp: Int, hDp: Int,
    ) {
        txt(rv, R.id.tag, m.tag, tagColor(m, look, accent), 12f)
        txt(rv, R.id.title, m.title, look.text, 18f)
        txt(rv, R.id.line1, m.line1Medium, look.textSecondary, 12f)

        val hasTimer = m.timerMillis != null
        vis(rv, R.id.header_right, hasTimer)
        if (hasTimer) {
            txt(rv, R.id.timer_label, m.timerLabel ?: "", look.textSecondary, 11f)
            chrono(rv, R.id.timer, m.timerMillis ?: 0L, look.text, 24f)
        }
        progress(rv, m, look, accent)

        footer(rv, m, look)

        // Список уроков дня
        rv.removeAllViews(R.id.rows)
        val lessons = m.listLessons
        val n = lessons.size
        if (n == 0) return

        val breakAccent = Palette.look(settings, dark, Kind.BREAK).accent
        val bigAccent = Palette.look(settings, dark, Kind.BIG_BREAK).accent

        val avail = hDp - 20 - 64 - 22 - 8
        val withBreaks = n * 30 + (n - 1) * 15 <= avail
        val lessonsOnly = n * 30 <= avail
        var from = 0
        var count = n
        if (!withBreaks && !lessonsOnly) {
            val cap = maxOf(1, avail / 30)
            val anchor = if (m.currentIndex >= 0) m.currentIndex else maxOf(m.breakAfterIndex + 1, 0)
            from = (anchor - 1).coerceIn(0, maxOf(0, n - cap))
            count = minOf(cap, n)
        }

        for (i in from until from + count) {
            val l = lessons[i]
            val isCurrent = i == m.currentIndex
            val isPast = i <= m.pastUpTo
            // если перемены в списке не помещаются — подсвечиваем урок, который будет после перемены
            val isNextAfterBreak = !withBreaks && m.breakAfterIndex >= 0 && i == m.breakAfterIndex + 1
            rv.addView(R.id.rows, lessonRow(ctx, l, look, dark, isCurrent, isPast, isNextAfterBreak))
            if (withBreaks && i < n - 1) {
                val len = Duration.between(l.end, lessons[i + 1].start).toMinutes().toInt()
                if (len > 0) {
                    rv.addView(
                        R.id.rows,
                        breakRow(ctx, len, m.bigBreakMin, m.breakAfterIndex == i, look, breakAccent, bigAccent)
                    )
                }
            }
        }
    }

    private fun lessonRow(
        ctx: Context, l: Lesson, look: Palette.Look, dark: Boolean,
        isCurrent: Boolean, isPast: Boolean, isNextAfterBreak: Boolean,
    ): RemoteViews {
        val r = RemoteViews(ctx.packageName, R.layout.widget_row_lesson)
        val color = Subjects.color(l.subject)
        val bgAlpha = when {
            isCurrent -> 235
            isNextAfterBreak -> 120
            isPast -> 22
            else -> if (dark) 75 else 55
        }
        tint(r, R.id.row_bg, color, bgAlpha)
        tint(r, R.id.chip, if (isCurrent) WHITE else color, if (isCurrent) 70 else if (isPast) 120 else 255)
        val primary = if (isCurrent) WHITE else if (isPast) look.textSecondary else look.text
        val secondary = if (isCurrent) withAlpha(WHITE, 220) else look.textSecondary
        r.setTextViewText(R.id.num, l.number.toString())
        r.setTextColor(R.id.num, WHITE)
        txt(r, R.id.subject, Subjects.display(l.subject, true), primary)
        txt(r, R.id.room, Fmt.room(l.room), secondary)
        txt(r, R.id.time, Fmt.range(l.start, l.end), secondary)
        return r
    }

    private fun breakRow(
        ctx: Context, len: Int, bigMin: Int, isCurrent: Boolean, look: Palette.Look,
        breakAccent: Int, bigAccent: Int,
    ): RemoteViews {
        val r = RemoteViews(ctx.packageName, R.layout.widget_row_break)
        val big = len >= bigMin
        val text = when {
            big && isCurrent -> "Большая перемена · $len мин · сейчас"
            big -> "Большая перемена · $len мин"
            isCurrent -> "Перемена · $len мин · сейчас"
            else -> "перемена $len мин"
        }
        val bg = if (big) bigAccent else breakAccent
        val bgAlpha = when {
            isCurrent -> 225
            big -> 80
            else -> 0
        }
        tint(r, R.id.br_bg, bg, bgAlpha)
        val color = when {
            isCurrent -> WHITE
            big -> look.text
            else -> look.textSecondary
        }
        txt(r, R.id.br_text, text, color)
        return r
    }

    // ───────────────────────── общие куски ─────────────────────────

    /** «осталось 12:34» + полоса прогресса в нижней части карточки. */
    private fun timerBlock(
        rv: RemoteViews, m: UiModel, look: Palette.Look, accent: Int, labelSp: Float, timerSp: Float,
    ) {
        val ms = m.timerMillis
        vis(rv, R.id.timer_row, ms != null)
        if (ms != null) {
            txt(rv, R.id.timer_label, m.timerLabel ?: "", look.textSecondary, labelSp)
            chrono(rv, R.id.timer, ms, look.text, timerSp)
        }
        progress(rv, m, look, accent)
    }

    private fun progress(rv: RemoteViews, m: UiModel, look: Palette.Look, accent: Int) {
        val p = m.progress
        vis(rv, R.id.prog, p != null)
        if (p != null) {
            tint(rv, R.id.prog_track, look.text, 45)
            tint(rv, R.id.prog_fill, accent, 255)
            rv.setInt(R.id.prog_fill, "setImageLevel", (p.coerceIn(0f, 1f) * 10000).toInt())
        }
    }

    /** Нижняя строка: «Конец уроков в 14:30 · осталось 3:05:12». */
    private fun footer(rv: RemoteViews, m: UiModel, look: Palette.Look) {
        val end = m.end
        val text = end?.text ?: m.listCaption
        vis(rv, R.id.footer, text != null)
        if (text != null) txt(rv, R.id.end_text, text, look.textSecondary, 12f)
        val left = end?.millisLeft
        vis(rv, R.id.end_label, left != null)
        vis(rv, R.id.end_timer, left != null)
        if (left != null) {
            txt(rv, R.id.end_label, "осталось", look.textSecondary, 11f)
            chrono(rv, R.id.end_timer, left, look.text, 12f)
        }
    }

    private fun tagColor(m: UiModel, look: Palette.Look, accent: Int): Int =
        if (m.kind == Kind.IDLE) look.textSecondary else readableAccent(accent, look.dark)

    /** На тёмном фоне цвет предмета немного осветляем, чтобы подпись читалась. */
    private fun readableAccent(c: Int, dark: Boolean): Int {
        if (!dark) return c
        val f = 0.35f
        return Color.rgb(
            (Color.red(c) + (255 - Color.red(c)) * f).toInt(),
            (Color.green(c) + (255 - Color.green(c)) * f).toInt(),
            (Color.blue(c) + (255 - Color.blue(c)) * f).toInt(),
        )
    }

    private fun withAlpha(color: Int, a: Int): Int =
        Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))

    private fun txt(rv: RemoteViews, id: Int, text: CharSequence, color: Int, sp: Float? = null) {
        rv.setTextViewText(id, text)
        rv.setTextColor(id, color)
        if (sp != null) rv.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp)
    }

    private fun vis(rv: RemoteViews, id: Int, visible: Boolean) {
        rv.setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)
    }

    /** Красит ImageView в цвет (без прозрачности) и задаёт ему прозрачность отдельно. */
    private fun tint(rv: RemoteViews, id: Int, color: Int, alpha: Int) {
        rv.setInt(id, "setColorFilter", color or 0xFF000000.toInt())
        rv.setInt(id, "setImageAlpha", alpha.coerceIn(0, 255))
    }

    /** Таймер обратного отсчёта: тикает сам, без обновления виджета и без разрешений. */
    private fun chrono(rv: RemoteViews, id: Int, millis: Long, color: Int, sp: Float) {
        rv.setChronometerCountDown(id, true)
        rv.setChronometer(id, SystemClock.elapsedRealtime() + millis, null, true)
        rv.setTextColor(id, color)
        rv.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp)
    }

    private fun openAppIntent(ctx: Context): PendingIntent {
        val intent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            ctx, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
