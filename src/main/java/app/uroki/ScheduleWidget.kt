package app.uroki

import android.app.*
import android.appwidget.*
import android.content.*
import android.os.*
import android.widget.RemoteViews

class ScheduleWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = refresh(c)

    override fun onReceive(c: Context, i: Intent) {
        super.onReceive(c, i)
        if (i.action == ACTION || i.action == Intent.ACTION_BOOT_COMPLETED) refresh(c)
    }

    companion object {
        const val ACTION = "app.uroki.REFRESH"

        fun refresh(c: Context) {
            val s = Schedule.state()
            val m = AppWidgetManager.getInstance(c)
            val v = RemoteViews(c.packageName, R.layout.widget).apply {
                setImageViewBitmap(R.id.tex, Texture.make(s.textureKey, 640, 320))
                setTextViewText(R.id.label, s.label)
                setTextViewText(R.id.title, s.title)
                setTextViewText(R.id.tlabel, s.timerLabel)
                // таймер тикает сам, без обновлений виджета
                setChronometerCountDown(R.id.timer, true)
                setChronometer(R.id.timer, SystemClock.elapsedRealtime() + s.targetMs - System.currentTimeMillis(), null, true)
                setTextViewText(R.id.next, s.nextLine)
                setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            }
            m.updateAppWidget(m.getAppWidgetIds(ComponentName(c, ScheduleWidget::class.java)), v)
            Alerts.apply(c, s)
            // следующее обновление — ровно в момент звонка
            val pi = PendingIntent.getBroadcast(c, 1, Intent(c, ScheduleWidget::class.java).setAction(ACTION), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val am = c.getSystemService(AlarmManager::class.java)
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.targetMs, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.targetMs, pi)
        }
    }
}
