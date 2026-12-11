package com.example.raspisanie

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var edit: EditText
    private lateinit var msg: TextView
    private val chips = ArrayList<TextView>()

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun label(t: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = size
        v.setTextColor(color)
        if (bold) v.setTypeface(null, Typeface.BOLD)
        return v
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val muted = 0xFFB5C2C9.toInt()
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(32), dp(16), dp(32))

        root.addView(label("Моё расписание", 24f, Color.WHITE, true))
        val hint = label(
            "День недели пишется на отдельной строке (Пн, Вт, Ср…), под ним уроки: 10:00-10:45 Математика, 24. Кабинет можно не указывать.",
            14f, muted
        )
        hint.setPadding(0, dp(8), 0, dp(12))
        root.addView(hint)

        edit = EditText(this)
        edit.setText(Sched.load(this).ifEmpty { Sched.EXAMPLE })
        edit.minLines = 10
        edit.gravity = Gravity.TOP
        edit.typeface = Typeface.MONOSPACE
        edit.textSize = 13f
        edit.setTextColor(Color.WHITE)
        edit.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        root.addView(edit, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val save = Button(this)
        save.text = "Сохранить"
        save.setOnClickListener { save() }
        val example = Button(this)
        example.text = "Вставить пример"
        example.setOnClickListener { edit.setText(Sched.EXAMPLE) }
        row.addView(save, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(example, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(row)

        msg = label("", 13f, 0xFFA8E6C0.toInt())
        root.addView(msg)

        val h = label("Стиль виджета", 18f, Color.WHITE, true)
        h.setPadding(0, dp(24), 0, dp(8))
        root.addView(h)

        Styles.all.forEachIndexed { i, st ->
            val chip = TextView(this)
            chip.background = getDrawable(st.bg)
            chip.setTextColor(st.main)
            chip.textSize = 15f
            chip.setPadding(dp(16), dp(14), dp(16), dp(14))
            chip.setOnClickListener {
                Sched.setStyle(this, i)
                paint()
                ScheduleWidget.refresh(this)
            }
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.bottomMargin = dp(8)
            chips.add(chip)
            root.addView(chip, lp)
        }
        paint()

        val how = label(
            "Чтобы добавить виджет: удерживайте палец на пустом месте рабочего стола, выберите «Виджеты», найдите «Расписание» и перетащите на экран.",
            13f, muted
        )
        how.setPadding(0, dp(16), 0, 0)
        root.addView(how)

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun paint() {
        val sel = Sched.styleIndex(this)
        chips.forEachIndexed { i, c ->
            c.text = (if (i == sel) "✓ " else "") + Styles.all[i].name + "\nМатематика · 18:32"
        }
    }

    private fun save() {
        val text = edit.text.toString()
        val r = Sched.parse(text)
        if (r.first.values.all { it.isEmpty() }) {
            msg.text = "Не найдено ни одного урока. Проверьте формат: 10:00-10:45 Математика, 24"
            return
        }
        Sched.save(this, text)
        msg.text = if (r.second.isEmpty()) "Сохранено" else "Сохранено. Пропущены строки: " + r.second.joinToString(", ")
        ScheduleWidget.refresh(this)
    }
}
