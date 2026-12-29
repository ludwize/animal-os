package com.ludwize.animalcare.remind

import com.ludwize.animalcare.data.tr
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ludwize.animalcare.R
import com.ludwize.animalcare.data.Reminder
import com.ludwize.animalcare.data.Rules
import com.ludwize.animalcare.data.Store
import com.ludwize.animalcare.data.TAG
import com.ludwize.animalcare.ui.MainActivity
import java.util.concurrent.TimeUnit

/** Reminder notifications: one alarm for the next due reminder + a 15-min WorkManager safety net. */
object Scheduler {
    const val CHANNEL = "podsetnici"
    private const val ACTION_FIRE = "com.ludwize.animalcare.FIRE"
    const val ACTION_DONE = "com.ludwize.animalcare.DONE"
    const val ACTION_SNOOZE = "com.ludwize.animalcare.SNOOZE"
    const val EXTRA_ID = "reminderId"
    const val EXTRA_AT = "reminderAt"

    fun createChannel(ctx: Context) {
        val ch = NotificationChannel(CHANNEL, tr("Podsetnici", "Reminders", "Recordatorios", "Promemoria", "Rappels"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = tr("Terapije, vakcine, kontrole", "Treatments, vaccines, checkups", "Tratamientos, vacunas, revisiones", "Terapie, vaccini, controlli", "Traitements, vaccins, contrôles")
        }
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            "reminder-check", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReminderWorker>(15, TimeUnit.MINUTES).build(),
        )
    }

    fun reschedule(ctx: Context) {
        // While notifications are blocked, overdue ones wait for the 15-min check instead of re-arming at once.
        val after = if (canNotify(ctx)) Long.MIN_VALUE else System.currentTimeMillis()
        val next = Rules.upcoming(Store.db.value).map { it.second }.filter { it > after }.minOrNull()
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            ctx, 1, Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_FIRE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(pi)
        if (next == null) return
        val at = maxOf(next, System.currentTimeMillis() + 1000)
        runCatching {
            if (canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }.onFailure { Log.w(TAG, "alarm failed", it); am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
    }

    /** True when reminders can fire at the exact minute (Android 12+ needs "Alarms & reminders" allowed). */
    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** Opens the system "Alarms & reminders" page for this app (Android 12+). */
    fun openExactAlarmSettings(ctx: Context) {
        if (Build.VERSION.SDK_INT < 31) return
        runCatching {
            ctx.startActivity(
                Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** Posts notifications for everything that is due and not yet notified. */
    fun fireDue(ctx: Context) {
        val now = System.currentTimeMillis()
        val due = if (canNotify(ctx)) Rules.upcoming(Store.db.value).filter { it.second <= now + 30_000 } else emptyList()
        if (due.isEmpty()) return reschedule(ctx)
        due.forEach { notify(ctx, it.first) }
        Store.markNotified(due.associate { it.first.id to maxOf(now, it.second) })
        Store.flushBlocking()
    }

    fun canNotify(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        val nm = NotificationManagerCompat.from(ctx)
        return nm.areNotificationsEnabled() && nm.getNotificationChannelCompat(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun notify(ctx: Context, r: Reminder) {
        val code = r.id.hashCode()
        val open = PendingIntent.getActivity(
            ctx, code, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, "reminders")
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun action(a: String) = PendingIntent.getBroadcast(
            ctx, code + a.hashCode(), Intent(ctx, ActionReceiver::class.java).setAction(a).putExtra(EXTRA_ID, r.id).putExtra(EXTRA_AT, r.at),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(r.title)
            .setContentText(r.notes.ifBlank { tr("Vreme je", "It's time", "Es la hora", "È ora", "C'est l'heure") })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, tr("Urađeno", "Done", "Hecho", "Fatto", "Fait"), action(ACTION_DONE))
            .addAction(0, tr("Za 30 min", "In 30 min", "En 30 min", "Tra 30 min", "Dans 30 min"), action(ACTION_SNOOZE))
            .build()
        NotificationManagerCompat.from(ctx).notify(code, n)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Scheduler.fireDue(ctx)
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra(Scheduler.EXTRA_ID) ?: return
        val shownAt = if (intent.hasExtra(Scheduler.EXTRA_AT)) intent.getLongExtra(Scheduler.EXTRA_AT, 0) else null
        // An old notification must not mark or move a later dose.
        if (Rules.stillOpen(Store.db.value, id, shownAt)) when (intent.action) {
            Scheduler.ACTION_DONE -> Store.completeReminder(id)
            Scheduler.ACTION_SNOOZE -> Store.snoozeReminder(id, 30)
        }
        Store.flushBlocking()
        NotificationManagerCompat.from(ctx).cancel(id.hashCode())
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Scheduler.reschedule(ctx)
    }
}

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        Scheduler.fireDue(applicationContext)
        return Result.success()
    }
}
