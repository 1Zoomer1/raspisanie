package com.example.raspisanie

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Calendar

class Row(var name: String, var room: String, var start: Int, var end: Int)

class MainActivity : Activity() {
    private val model = HashMap<Int, MutableList<Row>>()
    private var day = Calendar.MONDAY
    private var accent = 0
    private var bg = 0
    private var card = 0
    private var field = 0
    private val muted = 0xFF9AA7B2.toInt()

    private lateinit var dayBar: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var styleBox: LinearLayout
    private lateinit var msg: TextView

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(x: Int, y: Int) = (x * (1 - t) + y * t).toInt()
        return Color.rgb(
            ch(Color.red(a), Color.red(b)),
            ch(Color.green(a), Color.green(b)),
            ch(Color.blue(a), Color.blue(b))
        )
    }

    private fun shape(color: Int, radius: Int, stroke: Int = 0, strokeW: Int = 0): GradientDrawable {
        val g = GradientDrawable()
        g.shape = GradientDrawable.RECTANGLE
        g.cornerRadius = dp(radius).toFloat()
        g.setColor(color)
        if (strokeW > 0) g.setStroke(dp(strokeW), stroke)
        return g
    }

    private fun lp(top: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(MATCH, WRAP)
        p.topMargin = dp(top)
        return p
    }

    private fun text(t: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = size
        v.setTextColor(color)
        if (bold) v.setTypeface(null, Typeface.BOLD)
        return v
    }

    private fun section(t: String): TextView = text(t, 18f, Color.WHITE, true)

    private fun button(t: String, filled: Boolean, onClick: () -> Unit): TextView {
        val v = text(t, 16f, if (filled) Color.WHITE else accent, true)
        v.gravity = Gravity.CENTER
        v.setPadding(dp(16), dp(14), dp(16), dp(14))
        v.background = if (filled) shape(accent, 14) else shape(card, 14, accent, 1)
        v.setOnClickListener { onClick() }
        return v
    }

    private fun input(hint: String, value: String): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setText(value)
        e.setTextColor(Color.WHITE)
        e.setHintTextColor(muted)
        e.textSize = 16f
        e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        e.setSingleLine(true)
        e.background = shape(field, 12)
        e.setPadding(dp(12), dp(12), dp(12), dp(12))
        return e
    }

    private fun watch(e: EditText, f: (String) -> Unit) {
        e.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { f(s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
    }

    private fun hm(s: Int) = "%02d:%02d".format(s / 3600, s % 3600 / 60)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        accent = Accent.colors[Sched.accentIndex(this)]
        bg = mix(0xFF0B0F14.toInt(), accent, 0.10f)
        card = mix(bg, Color.WHITE, 0.07f)
        field = mix(bg, Color.BLACK, 0.35f)
        window.decorView.setBackgroundColor(bg)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        for ((d, ls) in Sched.parse(Sched.load(this)).first) {
            model[d] = ls.map { Row(it.name, it.room, it.start, it.end) }.toMutableList()
        }
        day = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(20), dp(40), dp(20), dp(40))

        // Заголовок
        val head = LinearLayout(this)
        head.gravity = Gravity.CENTER_VERTICAL
        val icon = ImageView(this)
        icon.setImageResource(R.drawable.app_icon)
        head.addView(icon, LinearLayout.LayoutParams(dp(56), dp(56)))
        val titles = LinearLayout(this)
        titles.orientation = LinearLayout.VERTICAL
        titles.setPadding(dp(14), 0, 0, 0)
        titles.addView(text("Расписание", 26f, Color.WHITE, true))
        titles.addView(text("Уроки и виджет для рабочего стола", 13f, muted))
        head.addView(titles)
        root.addView(head)

        // Уроки
        root.addView(section("Уроки"), lp(28))
        dayBar = LinearLayout(this)
        root.addView(dayBar, lp(10))
        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        root.addView(list, lp(0))
        paintDays()
        paintRows()

        root.addView(button("+ Добавить урок", false) {
            val rows = model.getOrPut(day) { mutableListOf() }
            val last = rows.lastOrNull()
            val s = if (last == null) 8 * 3600 + 30 * 60 else minOf(last.end + 15 * 60, 22 * 3600)
            rows.add(Row("", "", s, s + 45 * 60))
            paintRows()
        }, lp(12))

        root.addView(button("Сохранить расписание", true) {
            val bad = saveNow()
            msg.text = if (bad == 0) "Сохранено ✓" else "Сохранено. Уроков с неверным временем пропущено: $bad"
        }, lp(10))

        msg = text("", 13f, accent)
        msg.gravity = Gravity.CENTER
        root.addView(msg, lp(8))

        // Стиль виджета
        root.addView(section("Стиль виджета"), lp(28))
        styleBox = LinearLayout(this)
        styleBox.orientation = LinearLayout.VERTICAL
        root.addView(styleBox, lp(0))
        paintStyles()
        root.addView(button("Выбрать фото для размытого фона", false) {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 7)
        }, lp(8))

        // Цвет приложения
        root.addView(section("Цвет приложения"), lp(28))
        val colors = LinearLayout(this)
        Accent.colors.forEachIndexed { i, c ->
            val dot = View(this)
            val on = i == Sched.accentIndex(this)
            dot.background = shape(c, 20, Color.WHITE, if (on) 3 else 0)
            dot.setOnClickListener {
                saveNow()
                Sched.setAccent(this, i)
                recreate()
            }
            val p = LinearLayout.LayoutParams(dp(40), dp(40))
            p.rightMargin = dp(12)
            colors.addView(dot, p)
        }
        root.addView(colors, lp(12))

        root.addView(
            text(
                "Как добавить виджет: удерживайте палец на пустом месте рабочего стола, выберите «Виджеты», найдите «Расписание» и перетащите на экран.",
                13f, muted
            ), lp(28)
        )

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun paintDays() {
        dayBar.removeAllViews()
        Sched.ORDER.forEachIndexed { i, d ->
            val on = d == day
            val t = text(Sched.SHORT[i], 14f, if (on) Color.WHITE else muted, on)
            t.gravity = Gravity.CENTER
            t.setPadding(0, dp(10), 0, dp(10))
            t.background = shape(if (on) accent else card, 12)
            t.setOnClickListener {
                day = d
                paintDays()
                paintRows()
            }
            val p = LinearLayout.LayoutParams(0, WRAP, 1f)
            if (i > 0) p.leftMargin = dp(4)
            dayBar.addView(t, p)
        }
    }

    private fun paintRows() {
        list.removeAllViews()
        val rows = model.getOrPut(day) { mutableListOf() }
        if (rows.isEmpty()) rows.add(Row("", "", 8 * 3600 + 30 * 60, 9 * 3600 + 15 * 60))
        for (r in rows) list.addView(rowView(r), lp(10))
    }

    private fun rowView(r: Row): View {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.background = shape(card, 18)
        box.setPadding(dp(12), dp(12), dp(12), dp(12))

        val top = LinearLayout(this)
        top.gravity = Gravity.CENTER_VERTICAL
        val name = input("Урок, например Математика", r.name)
        watch(name) { r.name = it }
        top.addView(name, LinearLayout.LayoutParams(0, WRAP, 1f))
        val del = text("✕", 18f, muted)
        del.setPadding(dp(14), dp(6), dp(6), dp(6))
        del.setOnClickListener {
            model[day]?.remove(r)
            paintRows()
        }
        top.addView(del)
        box.addView(top)

        val bottom = LinearLayout(this)
        bottom.gravity = Gravity.CENTER_VERTICAL
        val room = input("Каб.", r.room)
        watch(room) { r.room = it }
        bottom.addView(room, LinearLayout.LayoutParams(dp(90), WRAP))
        bottom.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        bottom.addView(timeButton(r.start) { r.start = it })
        val dash = text("—", 16f, muted)
        dash.setPadding(dp(8), 0, dp(8), 0)
        bottom.addView(dash)
        bottom.addView(timeButton(r.end) { r.end = it })
        box.addView(bottom, lp(8))
        return box
    }

    private fun timeButton(initial: Int, set: (Int) -> Unit): TextView {
        var value = initial
        val t = text(hm(initial), 16f, Color.WHITE, true)
        t.gravity = Gravity.CENTER
        t.setPadding(dp(12), dp(12), dp(12), dp(12))
        t.background = shape(field, 12)
        t.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                value = h * 3600 + m * 60
                set(value)
                t.text = hm(value)
            }, value / 3600, value % 3600 / 60, true).show()
        }
        return t
    }

    private fun paintStyles() {
        styleBox.removeAllViews()
        val sel = Sched.styleIndex(this)
        Styles.all.forEachIndexed { i, st ->
            val chip = text((if (i == sel) "✓ " else "") + st.name + "\nМатематика · 18:32", 15f, st.main)
            chip.setPadding(dp(16), dp(14), dp(16), dp(14))
            var back: Drawable? = null
            if (st.photo) {
                val b = Blur.bitmap(this)
                if (b != null) back = BitmapDrawable(resources, b)
            }
            chip.background = back ?: getDrawable(st.bg)
            chip.setOnClickListener {
                Sched.setStyle(this, i)
                paintStyles()
                ScheduleWidget.refresh(this)
            }
            val wrap = LinearLayout(this)
            wrap.setPadding(dp(3), dp(3), dp(3), dp(3))
            if (i == sel) wrap.background = shape(Color.TRANSPARENT, 26, accent, 2)
            wrap.addView(chip, LinearLayout.LayoutParams(MATCH, WRAP))
            styleBox.addView(wrap, lp(8))
        }
    }

    /** Сохраняет расписание и обновляет виджет. Возвращает число уроков с неверным временем. */
    private fun saveNow(): Int {
        val out = HashMap<Int, List<Lesson>>()
        var bad = 0
        for ((d, rows) in model) {
            val ls = ArrayList<Lesson>()
            for (r in rows) {
                val n = r.name.trim().replace("\n", " ")
                if (n.isEmpty()) continue
                if (r.end <= r.start) { bad++; continue }
                ls.add(Lesson(r.start, r.end, n, r.room.trim().replace(",", " ")))
            }
            if (ls.isNotEmpty()) out[d] = ls
        }
        Sched.save(this, Sched.serialize(out))
        ScheduleWidget.refresh(this)
        return bad
    }

    override fun onPause() {
        saveNow()
        super.onPause()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == 7 && resultCode == RESULT_OK && uri != null) {
            if (Blur.fromUri(this, uri)) {
                Sched.setStyle(this, Styles.all.size - 1)
                paintStyles()
                ScheduleWidget.refresh(this)
                msg.text = "Фон обновлён"
            } else {
                msg.text = "Не удалось открыть картинку"
            }
        }
    }
}
