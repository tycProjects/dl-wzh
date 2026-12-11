package app.uroki

import java.util.Calendar

data class Lesson(val name: String, val start: Int, val end: Int)

object Schedule {
    val DAYS = listOf("Пн", "Вт", "Ср", "Чт", "Пт")
    private val plan = listOf(
        listOf("Разговоры о важном", "Труды", "Труды", "История", "Русский", "Литература", "Вероятность и статистика"),
        listOf("Алгебра", "Геометрия", "Русский", "География", "Английский", "Информатика", "Физра"),
        listOf("История", "Алгебра", "Русский", "Литература", "Физика", "ИЗО", "Английский"),
        listOf("Алгебра", "История", "География", "Русский", "Английский", "Горизонты"),
        listOf("Биология", "Музыка", "Русский", "Геометрия", "Физика", "Физра")
    )
    // начала уроков в минутах от полуночи: 8:00, 8:50, 9:50 (после 9:30–9:50), 10:50 (после 10:30–10:50), ...
    private val slots = listOf(480, 530, 590, 650, 700, 750, 800)

    // Чт и Пт: первый урок в 8:50 — сетка сдвинута на один слот
    fun day(d: Int): List<Lesson> {
        val off = if (d >= 3) 1 else 0
        return plan[d].mapIndexed { i, n -> Lesson(n, slots[i + off], slots[i + off] + 40) }
    }

    fun fmt(min: Int) = "%d:%02d".format(min / 60, min % 60)
    fun hms(ms: Long): String {
        val t = maxOf(ms, 0) / 1000
        return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t % 3600 / 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
    }
    fun today() = ((Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7).let { if (it > 4) 0 else it }

    data class State(
        val day: Int, val ahead: Int, val current: Lesson?, val next: Lesson?,
        val label: String, val title: String, val timerLabel: String, val targetMs: Long, val dayEndMs: Long?
    ) {
        val nextLine get() = next?.let { "Дальше · ${it.name} · " + (if (ahead > 0) DAYS[day] + " " else "") + fmt(it.start) } ?: "Это последний урок"
        val textureKey get() = (current ?: next)?.name ?: ""
    }

    fun state(now: Long = System.currentTimeMillis()): State {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        val dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        val mid = c.timeInMillis
        val m = ((now - mid) / 60000).toInt()
        for (ahead in 0..7) {
            val d = (dow + ahead) % 7
            if (d > 4) continue
            val ls = day(d)
            val i = ls.indexOfFirst { ahead > 0 || m < it.end }
            if (i < 0) continue
            val l = ls[i]
            val live = ahead == 0 && m >= l.start
            val at = { min: Int -> mid + ahead * 86_400_000L + min * 60_000L }
            val label = when { live -> "Сейчас"; ahead > 0 -> "Уроков нет"; m < ls[0].start -> "До уроков"; else -> "Перемена" }
            val title = when { live -> l.name; ahead > 0 -> "Отдых"; m < ls[0].start -> "Скоро в школу"; else -> "Перемена" }
            return State(
                d, ahead, if (live) l else null, if (live) ls.getOrNull(i + 1) else l,
                label, title, if (live) "до конца " else "до начала ",
                at(if (live) l.end else l.start), if (ahead == 0) at(ls.last().end) else null
            )
        }
        throw IllegalStateException()
    }
}
