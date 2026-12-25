package com.example.myapplication.powerlog

import android.app.job.JobParameters
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.concurrent.Executors

/**
 * Triggers the midnight 12:00 AM Google Drive backup job and re-schedules
 * the alarm after reboot or clock/timezone changes.
 */
class PowerLogBackupReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (!PowerLogPrefs.isAutoBackupEnabled(context)) {
            PowerLogBackupManager.cancelMidnightBackup(context)
            return
        }
        when (action) {
            PowerLogBackupManager.ACTION_MIDNIGHT_BACKUP -> {
                // Immediately arm next night's 12:00 AM alarm
                PowerLogBackupManager.scheduleNextMidnightBackup(context)
                if (PowerLogBackupManager.isValidAppsScriptUrl(PowerLogPrefs.getDriveBackupUrl(context))) {
                    PowerLogBackupManager.enqueueBackupJob(context)
                }
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> {
                PowerLogBackupManager.scheduleNextMidnightBackup(context)
            }
        }
    }
}

/**
 * Built-in Android JobService that waits for internet connectivity (NETWORK_TYPE_ANY)
 * and uploads the full PowerLog JSON backup to Google Drive via Apps Script.
 */
class PowerLogBackupJobService : JobService() {

    private val executor = Executors.newSingleThreadExecutor()

    override fun onStartJob(params: JobParameters?): Boolean {
        if (!PowerLogPrefs.isAutoBackupEnabled(this) ||
            !PowerLogBackupManager.isValidAppsScriptUrl(PowerLogPrefs.getDriveBackupUrl(this))
        ) {
            return false
        }
        executor.execute {
            val result = PowerLogBackupManager.performDriveBackup(applicationContext)
            val shouldRetry = result is BackupUploadResult.Failure &&
                !result.error.contains("Unauthorized", ignoreCase = true) &&
                !result.error.contains("Set a valid", ignoreCase = true)
            jobFinished(params, shouldRetry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        return true
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
