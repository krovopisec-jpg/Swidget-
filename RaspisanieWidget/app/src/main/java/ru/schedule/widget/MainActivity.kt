package ru.schedule.widget

import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AppRoot() }
    }

    override fun onResume() {
        super.onResume()
        // на случай, если будильник не сработал, пока приложение было закрыто
        WidgetUpdater.updateAll(this)
        Scheduler.scheduleNext(this)
    }
}

@Composable
private fun AppRoot() {
    val ctx = LocalContext.current
    val snap by remember { Repo.flow(ctx) }.collectAsStateCompat(Snapshot(DefaultSchedule.data(), AppSettings()))
    val dark = when (snap.settings.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val accent = Color(Palette.scheme(snap.settings.schemeId).accent)
    val scheme = if (dark) darkColorScheme(primary = accent, background = Color(0xFF0F1420), surface = Color(0xFF182033))
    else lightColorScheme(primary = accent, background = Color(0xFFFBFCFF), surface = Color(0xFFFFFFFF))

    MaterialTheme(colorScheme = scheme) {
        var tab by remember { mutableIntStateOf(0) }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Расписание", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Виджеты", "Уроки и звонки", "Настройки").forEachIndexed { i, t ->
                        Pill(t, tab == i) { tab = i }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.weight(1f)) {
                    when (tab) {
                        0 -> PreviewTab(snap)
                        1 -> ScheduleTab(snap)
                        else -> SettingsTab(snap)
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> kotlinx.coroutines.flow.Flow<T>.collectAsStateCompat(initial: T): androidx.compose.runtime.State<T> =
    androidx.compose.runtime.produceState(initialValue = initial, this) { collect { value = it } }

@Composable
private fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
}

// ───────────────────────── Предпросмотр виджетов ─────────────────────────

@Composable
private fun PreviewTab(snap: Snapshot) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { delay(30_000); tick++ }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "Так выглядят виджеты прямо сейчас (по московскому времени). Нажми кнопку, чтобы добавить на главный экран.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
        )
        WidgetCard("Маленький", "Текущий урок и таймер", WidgetSize.SMALL, 160, 160, snap, tick)
        WidgetCard("Средний", "Текущий и следующий урок, конец уроков", WidgetSize.MEDIUM, 330, 150, snap, tick)
        WidgetCard("Большой", "Все уроки дня, текущий и перемены подсвечены", WidgetSize.LARGE, 330, 340, snap, tick)
        Text(
            "Если кнопка не сработала: удерживай пустое место на рабочем столе → «Виджеты» → «Расписание».",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
        )
    }
}

@Composable
private fun WidgetCard(
    title: String, subtitle: String, size: WidgetSize, wDp: Int, hDp: Int, snap: Snapshot, tick: Int,
) {
    val ctx = LocalContext.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AndroidView(
                    modifier = Modifier.width(wDp.dp).height(hDp.dp),
                    factory = { c -> FrameLayout(c) },
                    update = { frame ->
                        @Suppress("UNUSED_EXPRESSION") tick
                        frame.removeAllViews()
                        val rv = WidgetRenderer.build(ctx, size, wDp, hDp, snap, ScheduleEngine.now())
                        frame.addView(rv.apply(ctx, frame))
                    },
                )
            }
            Button(onClick = { pinWidget(ctx, size) }, modifier = Modifier.fillMaxWidth()) {
                Text("Добавить на главный экран")
            }
        }
    }
}

private fun pinWidget(ctx: Context, size: WidgetSize) {
    val mgr = AppWidgetManager.getInstance(ctx)
    if (mgr.isRequestPinAppWidgetSupported) {
        mgr.requestPinAppWidget(ComponentName(ctx, WidgetUpdater.providerClass(size)), null, null)
    } else {
        Toast.makeText(
            ctx, "Лаунчер не поддерживает кнопку. Добавь виджет вручную: долгое нажатие на рабочем столе → Виджеты.",
            Toast.LENGTH_LONG,
        ).show()
    }
}

// ───────────────────────── Расписание и звонки ─────────────────────────

private data class EditTarget(val day: Int, val index: Int?) // index == null — новый урок

@Composable
private fun ScheduleTab(snap: Snapshot) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var day by remember { mutableIntStateOf(ScheduleEngine.now().dayOfWeek.value.coerceAtMost(6)) }
    var edit by remember { mutableStateOf<EditTarget?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    val lessons = snap.schedule.lessons(day)

    fun save(newList: List<Lesson>) {
        // номера уроков перенумеровываем по времени начала
        val sorted = newList.sortedBy { it.start }.mapIndexed { i, l -> l.copy(number = i + 1) }
        val map = snap.schedule.days.toMutableMap()
        map[day] = sorted
        scope.launch { Repo.saveSchedule(ctx, ScheduleData(map)) }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (d in 1..7) Pill(Fmt.dayShort(d), day == d) { day = d }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(Fmt.cap(Fmt.dayName(day)), fontWeight = FontWeight.Bold, fontSize = 20.sp)
            if (lessons.isEmpty()) {
                Text("Уроков нет. Добавь урок кнопкой ниже.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
            }
            lessons.forEachIndexed { i, l ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(Color(Subjects.color(l.subject)).copy(alpha = 0.16f))
                        .clickable { edit = EditTarget(day, i) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(Color(Subjects.color(l.subject))),
                        contentAlignment = Alignment.Center,
                    ) { Text(l.number.toString(), color = Color.White, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(l.subject, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            Fmt.join(Fmt.room(l.room), Fmt.range(l.start, l.end)),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        )
                    }
                }
                val next = lessons.getOrNull(i + 1)
                if (next != null) {
                    val len = java.time.Duration.between(l.end, next.start).toMinutes().toInt()
                    val big = len >= snap.settings.bigBreakMin
                    Text(
                        (if (big) "Большая перемена · " else "Перемена · ") + Fmt.minutes(len),
                        fontSize = 12.sp,
                        color = if (big) Color(0xFFD98200) else Color(0xFF0E9F90),
                        modifier = Modifier.padding(start = 42.dp),
                    )
                }
            }
            Button(onClick = { edit = EditTarget(day, null) }, modifier = Modifier.fillMaxWidth()) {
                Text("Добавить урок")
            }
            OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Сбросить всё расписание к исходному")
            }
        }
    }

    edit?.let { t ->
        val current = t.index?.let { lessons.getOrNull(it) }
        LessonDialog(
            initial = current,
            canDelete = current != null,
            onDismiss = { edit = null },
            onDelete = {
                save(lessons.filterIndexed { i, _ -> i != t.index })
                edit = null
            },
            onSave = { l ->
                save(if (t.index == null) lessons + l else lessons.mapIndexed { i, old -> if (i == t.index) l else old })
                edit = null
            },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Сбросить расписание?") },
            text = { Text("Все твои правки уроков и звонков будут заменены исходным расписанием.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { Repo.resetSchedule(ctx) }
                    confirmReset = false
                }) { Text("Сбросить") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun LessonDialog(
    initial: Lesson?, canDelete: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Lesson) -> Unit,
) {
    val ctx = LocalContext.current
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var room by remember { mutableStateOf(initial?.room ?: "") }
    var start by remember { mutableStateOf(initial?.start ?: LocalTime.of(8, 0)) }
    var end by remember { mutableStateOf(initial?.end ?: LocalTime.of(8, 45)) }
    val valid = subject.isNotBlank() && end.isAfter(start)

    fun pick(cur: LocalTime, set: (LocalTime) -> Unit) {
        TimePickerDialog(ctx, { _, h, m -> set(LocalTime.of(h, m)) }, cur.hour, cur.minute, true).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый урок" else "Урок ${initial.number}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(subject, { subject = it }, label = { Text("Предмет") }, singleLine = true)
                OutlinedTextField(room, { room = it }, label = { Text("Кабинет") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pick(start) { start = it } }, modifier = Modifier.weight(1f)) {
                        Text("Начало ${Fmt.hhmm(start)}")
                    }
                    OutlinedButton(onClick = { pick(end) { end = it } }, modifier = Modifier.weight(1f)) {
                        Text("Конец ${Fmt.hhmm(end)}")
                    }
                }
                if (!end.isAfter(start)) {
                    Text("Конец должен быть позже начала", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onSave(Lesson(initial?.number ?: 0, subject.trim(), room.trim(), start, end)) },
            ) { Text("Сохранить") }
        },
        dismissButton = {
            Row {
                if (canDelete) TextButton(onClick = onDelete) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Отмена") }
            }
        },
    )
}

// ───────────────────────── Настройки ─────────────────────────

@Composable
private fun SettingsTab(snap: Snapshot) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = snap.settings
    fun save(n: AppSettings) { scope.launch { Repo.saveSettings(ctx, n) } }

    var opacity by remember(s.opacity) { mutableStateOf(s.opacity.toFloat()) }
    var bigBreak by remember(s.bigBreakMin) { mutableStateOf(s.bigBreakMin.toFloat()) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Цветовая схема", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Palette.schemes.forEach { sc ->
                val sel = sc.id == s.schemeId
                Column(
                    Modifier.clip(RoundedCornerShape(14.dp))
                        .background(if (sel) Color(sc.accent).copy(alpha = 0.18f) else Color.Transparent)
                        .clickable { save(s.copy(schemeId = sc.id)) }
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(Color(sc.accent)))
                    Spacer(Modifier.height(4.dp))
                    Text(sc.title, fontSize = 12.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }

        Text("Тема", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Как в системе", "Светлая", "Тёмная").forEachIndexed { i, t ->
                Pill(t, s.themeMode == i) { save(s.copy(themeMode = i)) }
            }
        }

        Text("Прозрачность виджетов: ${opacity.toInt()}%", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Slider(
            value = opacity,
            onValueChange = { opacity = it },
            onValueChangeFinished = { save(s.copy(opacity = opacity.toInt())) },
            valueRange = 20f..100f,
        )

        Text("Большая перемена — от ${bigBreak.toInt()} мин", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Slider(
            value = bigBreak,
            onValueChange = { bigBreak = it },
            onValueChangeFinished = { save(s.copy(bigBreakMin = bigBreak.toInt())) },
            valueRange = 10f..40f,
        )
        Text(
            "Перемены этой длины и больше подсвечиваются отдельным цветом.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
        )
    }
}
