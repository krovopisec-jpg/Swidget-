package ru.schedule.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle

/** Общая логика трёх виджетов: любое событие -> перерисовать все виджеты и поставить следующий будильник. */
abstract class BaseWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAll(context)
        Scheduler.scheduleNext(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle,
    ) {
        // виджет растянули/сжали — перерисовываем под новый размер
        WidgetUpdater.updateAll(context)
    }

    override fun onEnabled(context: Context) {
        Scheduler.scheduleNext(context)
    }

    override fun onDisabled(context: Context) {
        if (!WidgetUpdater.hasWidgets(context)) Scheduler.cancel(context)
    }
}

class SmallWidget : BaseWidgetProvider()
class MediumWidget : BaseWidgetProvider()
class LargeWidget : BaseWidgetProvider()

object WidgetUpdater {
    private val providers: List<Pair<Class<*>, WidgetSize>> = listOf(
        SmallWidget::class.java to WidgetSize.SMALL,
        MediumWidget::class.java to WidgetSize.MEDIUM,
        LargeWidget::class.java to WidgetSize.LARGE,
    )

    fun providerClass(size: WidgetSize): Class<*> = providers.first { it.second == size }.first

    fun hasWidgets(ctx: Context): Boolean {
        val mgr = AppWidgetManager.getInstance(ctx)
        return providers.any { (cls, _) ->
            mgr.getAppWidgetIds(ComponentName(ctx, cls)).isNotEmpty()
        }
    }

    fun updateAll(ctx: Context) {
        val app = ctx.applicationContext
        try {
            val mgr = AppWidgetManager.getInstance(app)
            val snap = Repo.load(app)
            val now = ScheduleEngine.now()
            for ((cls, size) in providers) {
                for (id in mgr.getAppWidgetIds(ComponentName(app, cls))) {
                    val (w, h) = dims(app, mgr.getAppWidgetOptions(id), size)
                    mgr.updateAppWidget(id, WidgetRenderer.build(app, size, w, h, snap, now))
                }
            }
        } catch (e: Exception) {
            // виджет не должен ронять процесс
        }
    }

    private fun dims(ctx: Context, opts: Bundle, size: WidgetSize): Pair<Int, Int> {
        val defW = when (size) { WidgetSize.SMALL -> 110; else -> 250 }
        val defH = when (size) { WidgetSize.LARGE -> 280; else -> 110 }
        val portrait = ctx.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val w = if (portrait) opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, defW)
        else opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, defW)
        val h = if (portrait) opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, defH)
        else opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, defH)
        return (if (w > 0) w else defW) to (if (h > 0) h else defH)
    }
}
