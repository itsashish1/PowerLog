package com.example.myapplication.powerlog

import android.app.job.JobParameters
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.concurrent.Executors

/**
 * Triggers the midnight 12:00 AM automatic backup:
 * 1. ALWAYS saves a zero-setup full JSON snapshot to Documents/PowerLog/powerlog-backup-YYYY-MM-DD.json.
 * 2. Keeps powerlog.db + powerlog_prefs.xml ready for Android OS Google Drive Auto Backup.
 * 3. If the user configured a Google Apps Script URL, also enqueues an automatic Drive upload job.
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
                PowerLogBackupManager.scheduleNextMidnightBackup(context)
                val pending = goAsync()
                Executors.newSingleThreadExecutor().execute {
                    try {
                        PowerLogBackupManager.saveLocalAutoBackup(context.applicationContext)
                        if (PowerLogBackupManager.isValidAppsScriptUrl(
                                PowerLogPrefs.getDriveBackupUrl(context.applicationContext),
                            )
                        ) {
                            PowerLogBackupManager.enqueueBackupJob(context.applicationContext)
                        }
                    } finally {
                        pending.finish()
                    }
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
 * and uploads the full PowerLog JSON backup to Google Drive via Apps Script (when configured).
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

    override fun onStopJob(params: JobParameters?): Boolean = true

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
