package com.example.raspisanie

import android.content.Context
import java.util.Calendar
import java.util.Locale

class Lesson(val start: Int, val end: Int, val name: String, val room: String)

class State(
    val label: String,
    val title: String,
    val meta: String,
    val timerLabel: String,
    val remaining: Int?,
    val progress: Int,
    val next: String,
    val boundary: Int?
)

class Style(
    val name: String,
    val bg: Int,
    val main: Int,
    val sub: Int,
    val light: Boolean,
    val photo: Boolean = false
)

object Styles {
    val all = listOf(
        Style("Тёмное стекло", R.drawable.bg_glass_dark, 0xFFFFFFFF.toInt(), 0xFFC3CED4.toInt(), false),
        Style("Светлое стекло", R.drawable.bg_glass_light, 0xFF14181B.toInt(), 0xFF4A5A62.toInt(), true),
        Style("Зелёный", R.drawable.bg_green, 0xFFFFFFFF.toInt(), 0xFFA9D4C4.toInt(), false),
        Style("Фиолетовый", R.drawable.bg_violet, 0xFFFFFFFF.toInt(), 0xFFC9C0F0.toInt(), false),
        Style("Чёрный", R.drawable.bg_black, 0xFFFFFFFF.toInt(), 0xFFB8BCC0.toInt(), false),
        Style("Размытое фото", R.drawable.bg_glass_dark, 0xFFFFFFFF.toInt(), 0xFFDDE5EA.toInt(), false, true)
    )
}

object Accent {
    val colors = intArrayOf(
        0xFF3B82F6.toInt(), 0xFF22D3EE.toInt(), 0xFF8B5CF6.toInt(),
        0xFFEC4899.toInt(), 0xFFF59E0B.toInt(), 0xFF34D399.toInt()
    )
}

object Sched {
    val ORDER = listOf(
        Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
        Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
    )
    val SHORT = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

    private val DAYS = mapOf(
        "пн" to Calendar.MONDAY, "вт" to Calendar.TUESDAY, "ср" to Calendar.WEDNESDAY,
        "чт" to Calendar.THURSDAY, "пт" to Calendar.FRIDAY, "сб" to Calendar.SATURDAY,
        "вс" to Calendar.SUNDAY
    )
    private val LESSON = Regex("""^(\d{1,2}):(\d{2})\s*[-–—]\s*(\d{1,2}):(\d{2})\s+(.+)$""")
    private val WORD = Regex("""^[а-яё]+[:.]?$""", RegexOption.IGNORE_CASE)

    private fun prefs(c: Context) = c.getSharedPreferences("p", Context.MODE_PRIVATE)
    fun load(c: Context): String = prefs(c).getString("sched", "") ?: ""
    fun save(c: Context, t: String) = prefs(c).edit().putString("sched", t).apply()
    fun styleIndex(c: Context): Int = prefs(c).getInt("style", 0).coerceIn(0, Styles.all.size - 1)
    fun setStyle(c: Context, i: Int) = prefs(c).edit().putInt("style", i).apply()
    fun accentIndex(c: Context): Int = prefs(c).getInt("accent", 0).coerceIn(0, Accent.colors.size - 1)
    fun setAccent(c: Context, i: Int) = prefs(c).edit().putInt("accent", i).apply()

    fun serialize(data: Map<Int, List<Lesson>>): String =
        ORDER.filter { !data[it].isNullOrEmpty() }.joinToString("\n\n") { d ->
            SHORT[ORDER.indexOf(d)] + "\n" + data.getValue(d).joinToString("\n") { l ->
                hm(l.start) + "-" + hm(l.end) + " " + l.name + ", " + l.room
            }
        }

    fun parse(text: String): Pair<Map<Int, List<Lesson>>, List<Int>> {
        val out = mutableMapOf<Int, MutableList<Lesson>>()
        val bad = mutableListOf<Int>()
        var cur = -1
        text.lines().forEachIndexed { i, raw ->
            val l = raw.trim()
            if (l.isEmpty()) return@forEachIndexed
            if (WORD.matches(l)) {
                val d = DAYS[l.lowercase(Locale.forLanguageTag("ru")).take(2)]
                if (d != null) {
                    cur = d
                    out.getOrPut(d) { mutableListOf() }
                    return@forEachIndexed
                }
            }
            val m = LESSON.find(l)
            if (m == null || cur < 0) {
                bad.add(i + 1)
                return@forEachIndexed
            }
            val g = m.groupValues
            val parts = g[5].split(",")
            val room = if (parts.size > 1) parts.last().trim() else ""
            val name = (if (parts.size > 1) parts.dropLast(1) else parts).joinToString(",").trim()
            out.getOrPut(cur) { mutableListOf() }.add(
                Lesson(g[1].toInt() * 3600 + g[2].toInt() * 60, g[3].toInt() * 3600 + g[4].toInt() * 60, name, room)
            )
        }
        return Pair(out.mapValues { e -> e.value.sortedBy { it.start } }, bad)
    }

    private fun hm(s: Int) = "%02d:%02d".format(s / 3600, s % 3600 / 60)
    private fun meta(l: Lesson) = hm(l.start) + " — " + hm(l.end) + (if (l.room.isNotEmpty()) " · Кабинет " + l.room else "")

    private fun plural(n: Int): String {
        val a = n % 10
        val b = n % 100
        return when {
            a == 1 && b != 11 -> "$n минуту"
            a in 2..4 && (b < 10 || b >= 20) -> "$n минуты"
            else -> "$n минут"
        }
    }

    fun state(ctx: Context): State {
        val c = Calendar.getInstance()
        val s = c.get(Calendar.HOUR_OF_DAY) * 3600 + c.get(Calendar.MINUTE) * 60 + c.get(Calendar.SECOND)
        val data = parse(load(ctx)).first
        val list = data[c.get(Calendar.DAY_OF_WEEK)] ?: emptyList()
        if (list.isEmpty()) {
            return if (data.isEmpty())
                State("Расписание", "Не добавлено", "Откройте приложение и добавьте уроки", "", null, 0, "", null)
            else
                State("Расписание", "Сегодня уроков нет", "Отдыхайте!", "", null, 0, "", null)
        }
        var cur: Lesson? = null
        var prev: Lesson? = null
        var next: Lesson? = null
        for ((i, l) in list.withIndex()) {
            if (s >= l.start && s < l.end) { cur = l; next = list.getOrNull(i + 1); break }
            if (l.start > s) { next = l; break }
            prev = l
        }
        val c1 = cur
        val p1 = prev
        val n1 = next
        val nx = if (n1 == null) "" else
            "Следующий: ${n1.name}\n${hm(n1.start)} — ${hm(n1.end)} · через ${plural((n1.start - s + 59) / 60)}"
        return when {
            c1 != null -> State(
                "Сейчас идёт урок", c1.name, meta(c1), "До конца урока", c1.end - s,
                (s - c1.start) * 100 / (c1.end - c1.start).coerceAtLeast(1), nx, c1.end - s
            )
            n1 != null && p1 != null -> State(
                "Сейчас перемена", "Перемена", hm(p1.end) + " — " + hm(n1.start), "До конца перемены", n1.start - s,
                (s - p1.end) * 100 / (n1.start - p1.end).coerceAtLeast(1), nx, n1.start - s
            )
            n1 != null -> State(
                "Уроки ещё не начались", "Первый урок в " + hm(n1.start), meta(n1), "До начала урока",
                n1.start - s, 0, "", n1.start - s
            )
            else -> State("На сегодня всё", "Уроки закончились", "", "", null, 0, "", null)
        }
    }
}
