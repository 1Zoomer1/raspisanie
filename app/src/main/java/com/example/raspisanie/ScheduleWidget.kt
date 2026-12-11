package com.example.raspisanie

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews

class ScheduleWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == TICK) refresh(context)
    }

    override fun onDisabled(context: Context) {
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(tickIntent(context))
    }

    companion object {
        const val TICK = "com.example.raspisanie.TICK"

        private fun tickIntent(c: Context): PendingIntent = PendingIntent.getBroadcast(
            c, 0, Intent(c, ScheduleWidget::class.java).setAction(TICK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        fun refresh(c: Context) {
            val mgr = AppWidgetManager.getInstance(c)
            val ids = mgr.getAppWidgetIds(ComponentName(c, ScheduleWidget::class.java))
            if (ids.isEmpty()) return

            val st = Sched.state(c)
            val th = Styles.all[Sched.styleIndex(c)]
            val rv = RemoteViews(c.packageName, R.layout.widget)

            val photo = if (th.photo) Blur.bitmap(c) else null
            if (photo != null) {
                rv.setInt(R.id.root, "setBackgroundResource", 0)
                rv.setViewVisibility(R.id.bgImage, View.VISIBLE)
                rv.setImageViewBitmap(R.id.bgImage, photo)
            } else {
                rv.setInt(R.id.root, "setBackgroundResource", th.bg)
                rv.setViewVisibility(R.id.bgImage, View.GONE)
            }
            for (id in listOf(R.id.label, R.id.meta, R.id.timerLabel, R.id.next)) rv.setTextColor(id, th.sub)
            rv.setTextColor(R.id.title, th.main)
            rv.setTextColor(R.id.timer, th.main)

            rv.setTextViewText(R.id.label, st.label)
            rv.setTextViewText(R.id.title, st.title)
            rv.setTextViewText(R.id.meta, st.meta)
            rv.setTextViewText(R.id.timerLabel, st.timerLabel)
            rv.setTextViewText(R.id.next, st.next)
            rv.setViewVisibility(R.id.next, if (st.next.isEmpty()) View.GONE else View.VISIBLE)

            val remaining = st.remaining
            if (remaining != null) {
                rv.setViewVisibility(R.id.timerRow, View.VISIBLE)
                rv.setViewVisibility(R.id.pbDark, if (th.light) View.GONE else View.VISIBLE)
                rv.setViewVisibility(R.id.pbLight, if (th.light) View.VISIBLE else View.GONE)
                rv.setProgressBar(R.id.pbDark, 100, st.progress, false)
                rv.setProgressBar(R.id.pbLight, 100, st.progress, false)
                rv.setChronometerCountDown(R.id.timer, true)
                rv.setChronometer(R.id.timer, SystemClock.elapsedRealtime() + remaining * 1000L, null, true)
            } else {
                rv.setViewVisibility(R.id.timerRow, View.GONE)
                rv.setViewVisibility(R.id.pbDark, View.GONE)
                rv.setViewVisibility(R.id.pbLight, View.GONE)
            }

            rv.setOnClickPendingIntent(
                R.id.root,
                PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            )
            mgr.updateAppWidget(ids, rv)

            val delay = minOf(60, st.boundary ?: 60).coerceAtLeast(1) + 1
            (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + delay * 1000L,
                tickIntent(c)
            )
        }
    }
}
