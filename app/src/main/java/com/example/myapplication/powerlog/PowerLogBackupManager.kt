package com.example.myapplication.powerlog

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class PowerLogBackupPayload(
    val version: Int = BACKUP_SCHEMA_VERSION,
    val exportedAtMs: Long,
    val smsNumber: String,
    val parseFields: List<String>,
    val splitAtMidnight: Boolean,
    val startDateMillis: Long,
    val rawCachedEventsJson: String?,
    val people: List<Person>,
    val rates: List<RateEntry>,
    val assignments: List<Triple<String, Long?, Long>>,
    val payments: List<PaymentRecord>,
) {
    companion object {
        const val BACKUP_SCHEMA_VERSION = 1
    }
}

sealed class BackupUploadResult {
    data class Success(val fileName: String, val message: String) : BackupUploadResult()
    data class Failure(val error: String) : BackupUploadResult()
}

object PowerLogBackupManager {

    const val ACTION_MIDNIGHT_BACKUP = "com.example.myapplication.ACTION_MIDNIGHT_BACKUP"
    private const val ALARM_REQUEST_CODE = 4401
    private const val JOB_ID_DRIVE_BACKUP = 4402
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 30_000

    val APPS_SCRIPT_TEMPLATE: String = """
        const FOLDER_NAME = 'PowerLog Backups';
        const MAX_FILES = 30; // Keep latest 30 daily backups
        const SECRET = ''; // Optional: must match Secret in PowerLog Settings

        function doPost(e) {
          try {
            const payload = JSON.parse(e.postData.contents);
            if (SECRET && payload.secret !== SECRET) {
              return ContentService.createTextOutput(JSON.stringify({ ok: false, error: 'Unauthorized' }))
                .setMimeType(ContentService.MimeType.JSON);
            }
            const folders = DriveApp.getFoldersByName(FOLDER_NAME);
            const folder = folders.hasNext() ? folders.next() : DriveApp.createFolder(FOLDER_NAME);
            const fileName = payload.fileName || ('powerlog-backup-' + Utilities.formatDate(new Date(), Session.getScriptTimeZone(), 'yyyy-MM-dd') + '.json');
            const content = typeof payload.backup === 'string' ? payload.backup : JSON.stringify(payload.backup, null, 2);

            // Replace same-day file instead of creating duplicates
            const existing = folder.getFilesByName(fileName);
            while (existing.hasNext()) {
              existing.next().setTrashed(true);
            }
            const file = folder.createFile(fileName, content, MimeType.PLAIN_TEXT);

            // Prune oldest backups beyond MAX_FILES
            const all = [];
            const iter = folder.getFiles();
            while (iter.hasNext()) {
              const f = iter.next();
              if (f.getName().indexOf('powerlog-backup-') === 0) all.push(f);
            }
            all.sort((a, b) => b.getDateCreated().getTime() - a.getDateCreated().getTime());
            for (let i = MAX_FILES; i < all.length; i++) {
              all[i].setTrashed(true);
            }

            return ContentService.createTextOutput(JSON.stringify({ ok: true, fileName: file.getName() }))
              .setMimeType(ContentService.MimeType.JSON);
          } catch (err) {
            return ContentService.createTextOutput(JSON.stringify({ ok: false, error: String(err) }))
              .setMimeType(ContentService.MimeType.JSON);
          }
        }
    """.trimIndent()

    fun isValidAppsScriptUrl(rawUrl: String): Boolean {
        val url = rawUrl.trim()
        return url.startsWith("https://script.google.com/", ignoreCase = true) ||
            url.startsWith("https://script.googleusercontent.com/", ignoreCase = true)
    }

    fun buildBackupFileName(timestampMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return "powerlog-backup-${fmt.format(Date(timestampMs))}.json"
    }

    /**
     * Returns the next local midnight trigger (00:00:05 AM tomorrow) strictly after [nowMs].
     */
    fun nextMidnightTriggerMillis(nowMs: Long = System.currentTimeMillis()): Long =
        Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun encodePayload(payload: PowerLogBackupPayload): String {
        val root = JSONObject()
        root.put("app", "PowerLog")
        root.put("version", payload.version)
        root.put("exportedAtMs", payload.exportedAtMs)

        val prefsObj = JSONObject().apply {
            put("smsNumber", payload.smsNumber)
            put("parseFields", JSONArray(payload.parseFields))
            put("splitAtMidnight", payload.splitAtMidnight)
            put("startDateMillis", payload.startDateMillis)
            if (payload.rawCachedEventsJson.isNullOrBlank()) {
                put("cachedEvents", JSONObject.NULL)
            } else {
                put("cachedEvents", payload.rawCachedEventsJson)
            }
        }
        root.put("prefs", prefsObj)

        val peopleArr = JSONArray()
        payload.people.forEach { p ->
            peopleArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("isSelf", p.isSelf)
                },
            )
        }

        val ratesArr = JSONArray()
        payload.rates.forEach { r ->
            ratesArr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("effectiveFromMs", r.effectiveFromMs)
                    put("ratePerHour", r.ratePerHour)
                    put("createdAtMs", r.createdAtMs)
                },
            )
        }

        val assignArr = JSONArray()
        payload.assignments.forEach { (key, personId, updatedMs) ->
            assignArr.put(
                JSONObject().apply {
                    put("sessionKey", key)
                    put("personId", personId ?: JSONObject.NULL)
                    put("updatedAtMs", updatedMs)
                },
            )
        }

        val payArr = JSONArray()
        payload.payments.forEach { p ->
            payArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("personId", p.personId)
                    put("amount", p.amount)
                    put("paidAtMs", p.paidAtMs)
                    put("method", p.method)
                    put("note", p.note)
                    put("createdAtMs", p.createdAtMs)
                },
            )
        }

        val dbObj = JSONObject().apply {
            put("people", peopleArr)
            put("rateHistory", ratesArr)
            put("assignments", assignArr)
            put("payments", payArr)
        }
        root.put("database", dbObj)
        return root.toString(2)
    }

    fun decodePayload(json: String): Result<PowerLogBackupPayload> = runCatching {
        val root = JSONObject(json)
        val appName = root.optString("app")
        require(appName.equals("PowerLog", ignoreCase = true) || root.has("database")) {
            "Invalid PowerLog backup file"
        }

        val version = root.optInt("version", PowerLogBackupPayload.BACKUP_SCHEMA_VERSION)
        val exportedAtMs = root.optLong("exportedAtMs", System.currentTimeMillis())

        val prefsObj = root.optJSONObject("prefs") ?: JSONObject()
        val smsNumber = prefsObj.optString("smsNumber", "")
        val fieldsArr = prefsObj.optJSONArray("parseFields")
        val parseFields = if (fieldsArr != null) {
            buildList {
                for (i in 0 until fieldsArr.length()) {
                    val f = fieldsArr.optString(i).trim()
                    if (f.isNotEmpty()) add(f)
                }
            }
        } else {
            PowerLogPrefs.defaultParseFields
        }
        val splitAtMidnight = prefsObj.optBoolean("splitAtMidnight", true)
        val startDateMillis = prefsObj.optLong("startDateMillis", defaultStartDateMillis())
        val rawCached = if (prefsObj.isNull("cachedEvents")) null else prefsObj.optString("cachedEvents", "")
            .takeIf { it.isNotBlank() }

        val dbObj = root.getJSONObject("database")

        val people = buildList {
            val arr = dbObj.optJSONArray("people") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    Person(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        isSelf = o.optBoolean("isSelf", false),
                    ),
                )
            }
        }

        val rates = buildList {
            val arr = dbObj.optJSONArray("rateHistory") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    RateEntry(
                        id = o.optLong("id", 0L),
                        effectiveFromMs = o.getLong("effectiveFromMs"),
                        ratePerHour = o.getDouble("ratePerHour"),
                        createdAtMs = o.optLong("createdAtMs", exportedAtMs),
                    ),
                )
            }
        }

        val assignments = buildList {
            val arr = dbObj.optJSONArray("assignments") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pid = if (o.isNull("personId")) null else o.getLong("personId")
                add(Triple(o.getString("sessionKey"), pid, o.optLong("updatedAtMs", exportedAtMs)))
            }
        }

        val payments = buildList {
            val arr = dbObj.optJSONArray("payments") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    PaymentRecord(
                        id = o.optLong("id", 0L),
                        personId = o.getLong("personId"),
                        amount = o.getDouble("amount"),
                        paidAtMs = o.getLong("paidAtMs"),
                        method = o.optString("method", "Cash"),
                        note = o.optString("note", ""),
                        createdAtMs = o.optLong("createdAtMs", o.getLong("paidAtMs")),
                    ),
                )
            }
        }

        PowerLogBackupPayload(
            version = version,
            exportedAtMs = exportedAtMs,
            smsNumber = smsNumber,
            parseFields = parseFields,
            splitAtMidnight = splitAtMidnight,
            startDateMillis = startDateMillis,
            rawCachedEventsJson = rawCached,
            people = people,
            rates = rates,
            assignments = assignments,
            payments = payments,
        )
    }

    fun captureCurrentBackup(context: Context): PowerLogBackupPayload {
        val db = PowerLogDb.getInstance(context)
        return PowerLogBackupPayload(
            exportedAtMs = System.currentTimeMillis(),
            smsNumber = PowerLogPrefs.getSmsNumber(context),
            parseFields = PowerLogPrefs.getParseFields(context),
            splitAtMidnight = PowerLogPrefs.isSplitAtMidnight(context),
            startDateMillis = PowerLogPrefs.getStartDateMillis(context),
            rawCachedEventsJson = PowerLogPrefs.getRawCachedEventsJson(context),
            people = db.getAllPeople(),
            rates = db.getRateHistoryDesc().sortedBy { it.effectiveFromMs },
            assignments = db.getAllAssignmentEntries(),
            payments = db.getAllPayments().sortedBy { it.id },
        )
    }

    fun exportBackupJson(context: Context): String =
        encodePayload(captureCurrentBackup(context))

    /**
     * Zero-setup automatic local backup: writes a full JSON snapshot to Documents/PowerLog/
     * (via MediaStore on Android 10+, no storage permission needed) so midnight backup ALWAYS
     * works out of the box without any user configuration.
     */
    fun saveLocalAutoBackup(context: Context): BackupUploadResult {
        val now = System.currentTimeMillis()
        val fileName = buildBackupFileName(now)
        val json = exportBackupJson(context)
        val bytes = json.toByteArray(Charsets.UTF_8)

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val relPath = "${Environment.DIRECTORY_DOCUMENTS}/PowerLog/"
                // Replace same-day backup file cleanly to avoid duplicate "(1)" copies
                resolver.delete(
                    MediaStore.Files.getContentUri("external"),
                    "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?",
                    arrayOf(relPath, fileName),
                )
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
                    ?: throw IllegalStateException("Could not create Documents/PowerLog/$fileName")
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IllegalStateException("Could not write $fileName")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "PowerLog")
                if (!dir.exists()) dir.mkdirs()
                File(dir, fileName).writeBytes(bytes)
                val existing = dir.listFiles { f -> f.name.startsWith("powerlog-backup-") }
                    ?.sortedByDescending { it.lastModified() }
                    .orEmpty()
                existing.drop(30).forEach { it.delete() }
            }
            // Also keep a copy inside app-private filesDir so it's included in Android OS backup too
            val internalDir = File(context.filesDir, "backups").apply { mkdirs() }
            File(internalDir, "powerlog-latest.json").writeBytes(bytes)
            PowerLogPrefs.recordLocalBackupResult(context, now, fileName)
            BackupUploadResult.Success(fileName, "Saved to Documents/PowerLog/$fileName")
        } catch (e: Exception) {
            val msg = e.message?.take(120) ?: e.javaClass.simpleName
            BackupUploadResult.Failure(msg)
        }
    }

    fun restoreFromJson(context: Context, json: String): Result<PowerLogBackupPayload> {
        val parsed = decodePayload(json)
        val payload = parsed.getOrElse { return Result.failure(it) }
        return runCatching {
            val db = PowerLogDb.getInstance(context)
            db.replaceAllData(
                people = payload.people,
                rates = payload.rates,
                assignments = payload.assignments,
                payments = payload.payments,
            )
            PowerLogPrefs.setSmsNumber(context, payload.smsNumber)
            PowerLogPrefs.setParseFields(context, payload.parseFields)
            PowerLogPrefs.setSplitAtMidnight(context, payload.splitAtMidnight)
            PowerLogPrefs.setStartDateMillis(context, payload.startDateMillis)
            PowerLogPrefs.setRawCachedEventsJson(context, payload.rawCachedEventsJson)
            payload
        }
    }

    /**
     * Uploads the full JSON backup synchronously to the configured Google Apps Script Web App URL.
     * Call from a background thread (Dispatchers.IO or JobService worker thread).
     */
    fun performDriveBackup(context: Context): BackupUploadResult {
        val url = PowerLogPrefs.getDriveBackupUrl(context)
        if (!isValidAppsScriptUrl(url)) {
            val err = "Set a valid Google Apps Script URL first"
            PowerLogPrefs.recordBackupResult(context, System.currentTimeMillis(), "Failed: $err")
            return BackupUploadResult.Failure(err)
        }

        val secret = PowerLogPrefs.getDriveBackupSecret(context)
        val now = System.currentTimeMillis()
        val fileName = buildBackupFileName(now)
        val backupJson = exportBackupJson(context)

        val requestBody = JSONObject().apply {
            if (secret.isNotBlank()) put("secret", secret)
            put("fileName", fileName)
            put("backup", backupJson)
        }.toString()

        return try {
            val responseText = postWithRedirectHandling(url, requestBody)
            val resp = runCatching { JSONObject(responseText) }.getOrNull()
            if (resp != null && resp.has("ok") && !resp.optBoolean("ok", false)) {
                val msg = resp.optString("error", "Script returned error")
                PowerLogPrefs.recordBackupResult(context, now, "Failed: $msg")
                BackupUploadResult.Failure(msg)
            } else {
                val savedName = resp?.optString("fileName")?.takeIf { it.isNotBlank() } ?: fileName
                PowerLogPrefs.recordBackupResult(context, now, "Success", savedName)
                BackupUploadResult.Success(savedName, "Backed up to Drive ($savedName)")
            }
        } catch (e: Exception) {
            val msg = e.message?.take(120) ?: e.javaClass.simpleName
            PowerLogPrefs.recordBackupResult(context, now, "Failed: $msg")
            BackupUploadResult.Failure(msg)
        }
    }

    private fun postWithRedirectHandling(targetUrl: String, jsonBody: String): String {
        var conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = false
            doOutput = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val bytes = jsonBody.toByteArray(Charsets.UTF_8)
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.outputStream.use { it.write(bytes) }

            val code = conn.responseCode
            if (code in listOf(HttpURLConnection.HTTP_MOVED_TEMP, HttpURLConnection.HTTP_MOVED_PERM, HttpURLConnection.HTTP_SEE_OTHER, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect missing Location header (HTTP $code)")
                }
                // Google Apps Script executes doPost() before returning 302 to googleusercontent.com for GET response
                val redirectConn = (URL(location).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/json")
                }
                return try {
                    readResponseBody(redirectConn)
                } finally {
                    redirectConn.disconnect()
                }
            }
            if (code !in 200..299) {
                val errBody = readStreamSafe(conn.errorStream)
                throw IllegalStateException("HTTP $code ${errBody.take(80)}".trim())
            }
            return readResponseBody(conn)
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private fun readResponseBody(conn: HttpURLConnection): String {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = readStreamSafe(stream)
        if (code !in 200..299) {
            throw IllegalStateException("HTTP $code ${body.take(80)}".trim())
        }
        return body
    }

    private fun readStreamSafe(stream: java.io.InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }

    // --- Midnight 12:00 AM Scheduler (AlarmManager -> JobScheduler) ---

    private fun midnightPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context.applicationContext, PowerLogBackupReceiver::class.java).apply {
            action = ACTION_MIDNIGHT_BACKUP
        }
        return PendingIntent.getBroadcast(
            context.applicationContext,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun scheduleNextMidnightBackup(context: Context) {
        if (!PowerLogPrefs.isAutoBackupEnabled(context)) {
            cancelMidnightBackup(context)
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMs = nextMidnightTriggerMillis()
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMs,
            midnightPendingIntent(context),
        )
    }

    fun cancelMidnightBackup(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(midnightPendingIntent(context))
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
        scheduler?.cancel(JOB_ID_DRIVE_BACKUP)
    }

    /**
     * Enqueues a network-aware background JobService so if the phone is offline at 12:00 AM,
     * Android automatically uploads once internet returns.
     */
    fun enqueueBackupJob(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        val component = ComponentName(context.applicationContext, PowerLogBackupJobService::class.java)
        val info = JobInfo.Builder(JOB_ID_DRIVE_BACKUP, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setBackoffCriteria(15 * 60_000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
            .setPersisted(true)
            .build()
        scheduler.schedule(info)
    }
}
