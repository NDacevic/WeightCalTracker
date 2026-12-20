package dev.nebojsadacevic.weightcaltracker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.nebojsadacevic.weightcaltracker.data.BackupAlarm
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Makes the daily backup when its alarm goes off (PLAN 7.3). It also wakes after the phone
 * starts, after the app is updated and when the clock is changed, as each of those drops the
 * alarm or moves its time; a backup missed meanwhile is made then.
 */
class BackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in WAKES) return
        val app = context.applicationContext as WeightCalApplication
        // A backup takes well under a second, inside the time a receiver is given.
        val pending = goAsync()
        app.scope.launch {
            try {
                app.autoBackup.catchUp()
            } finally {
                pending.finish()
            }
        }
    }

    internal companion object {
        /** The backup's own alarm. */
        const val ALARM = "dev.nebojsadacevic.weightcaltracker.DAILY_BACKUP"

        val WAKES = setOf(
            ALARM,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}

/**
 * The backup's alarm in the system's alarm manager. It is not exact, which needs a permission
 * the user grants by hand; while the phone sleeps it may come some minutes late.
 */
class SystemBackupAlarm(context: Context, private val zone: () -> ZoneId = ZoneId::systemDefault) : BackupAlarm {
    private val context = context.applicationContext
    private val manager = this.context.getSystemService(AlarmManager::class.java)

    override fun set(at: LocalDateTime) {
        val millis = at.atZone(zone()).toInstant().toEpochMilli()
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent())
    }

    override fun cancel() = manager.cancel(intent())

    private fun intent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, BackupReceiver::class.java).setAction(BackupReceiver.ALARM),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
