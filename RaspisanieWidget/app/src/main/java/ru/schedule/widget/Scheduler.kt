package ru.schedule.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Точные обновления виджетов по границам уроков и перемен через AlarmManager.
 * Время всегда московское (ScheduleEngine.ZONE); будильники ставятся по абсолютному моменту (epoch),
 * поэтому часовой пояс телефона на них не влияет.
 */
object Scheduler {
    const val ACTION_TICK = "ru.schedule.widget.TICK"

    private fun pending(ctx: Context): PendingIntent {
        val intent = Intent(ctx, UpdateReceiver::class.java).setAction(ACTION_TICK)
        return PendingIntent.getBroadcast(
            ctx, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun scheduleNext(ctx: Context) {
        val app = ctx.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(app)
        if (!WidgetUpdater.hasWidgets(app)) {
            am.cancel(pi)
            return
        }
        val snap = Repo.load(app)
        val next = ScheduleEngine.nextTrigger(snap.schedule, ScheduleEngine.now(), snap.settings.bigBreakMin)
        // +300 мс, чтобы к моменту срабатывания граница гарантированно осталась позади
        val at = next.toEpochMilli() + 300
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancel(ctx: Context) {
        val app = ctx.applicationContext
        (app.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending(app))
    }
}

/**
 * Принимает тики будильника, а также перезагрузку телефона, смену времени/даты/часового пояса
 * и обновление приложения — после каждого события обновляет виджеты и ставит следующий будильник.
 */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Scheduler.ACTION_TICK,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                WidgetUpdater.updateAll(context)
                Scheduler.scheduleNext(context)
            }
        }
    }
}
