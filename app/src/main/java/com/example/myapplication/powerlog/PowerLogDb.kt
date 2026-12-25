package com.example.myapplication.powerlog

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.runtime.Immutable

@Immutable
data class Person(
    val id: Long,
    val name: String,
    val isSelf: Boolean = false,
)

@Immutable
data class RateEntry(
    val id: Long,
    val effectiveFromMs: Long,
    val ratePerHour: Double,
    val createdAtMs: Long,
)

@Immutable
data class PaymentRecord(
    val id: Long,
    val personId: Long,
    val amount: Double,
    val paidAtMs: Long,
    val method: String = "Cash",
    val note: String = "",
    val createdAtMs: Long = paidAtMs,
)

/**
 * 100% offline native SQLite database for PowerLog water billing ("Hisab" & "Khata"):
 * - people: saved water recipients (seeded with "Apna Khet", is_self = 1)
 * - rate_history: append-only date-based ₹/hr rates (seeded with ₹30/hr from epoch 0)
 * - session_assignments: maps MOTOR_<startMs> -> person_id
 * - payments: Khatabook-style payment ledger per person
 */
class PowerLogDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        const val DB_NAME = "powerlog.db"
        const val DB_VERSION = 3

        const val TABLE_PEOPLE = "people"
        const val COL_PERSON_ID = "id"
        const val COL_PERSON_NAME = "name"
        const val COL_PERSON_IS_SELF = "is_self"

        const val TABLE_RATE_HISTORY = "rate_history"
        const val COL_RATE_ID = "id"
        const val COL_RATE_EFFECTIVE_MS = "effective_from_ms"
        const val COL_RATE_PER_HOUR = "rate_per_hour"
        const val COL_RATE_CREATED_MS = "created_at_ms"

        const val TABLE_ASSIGNMENTS = "session_assignments"
        const val COL_ASSIGN_KEY = "session_key"
        const val COL_ASSIGN_PERSON_ID = "person_id"
        const val COL_ASSIGN_UPDATED_MS = "updated_at_ms"

        const val TABLE_PAYMENTS = "payments"
        const val COL_PAY_ID = "id"
        const val COL_PAY_PERSON_ID = "person_id"
        const val COL_PAY_AMOUNT = "amount"
        const val COL_PAY_PAID_AT_MS = "paid_at_ms"
        const val COL_PAY_METHOD = "method"
        const val COL_PAY_NOTE = "note"
        const val COL_PAY_CREATED_MS = "created_at_ms"

        const val DEFAULT_SELF_NAME = "Apna Khet"
        const val DEFAULT_RATE_PER_HOUR = 30.0

        @Volatile
        private var instance: PowerLogDb? = null

        fun getInstance(context: Context): PowerLogDb =
            instance ?: synchronized(this) {
                instance ?: PowerLogDb(context).also { instance = it }
            }
    }

    override fun onCreate(db: SQLiteDatabase) {
        createHisabTables(db)
        createPaymentsTable(db)
        seedDefaults(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Non-destructive migrations preserving all existing people, rates, assignments & payments
        createHisabTables(db)
        createPaymentsTable(db)
        seedDefaults(db)
    }

    private fun createHisabTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_PEOPLE (
                $COL_PERSON_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_PERSON_NAME TEXT NOT NULL UNIQUE COLLATE NOCASE,
                $COL_PERSON_IS_SELF INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_RATE_HISTORY (
                $COL_RATE_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_RATE_EFFECTIVE_MS INTEGER NOT NULL,
                $COL_RATE_PER_HOUR REAL NOT NULL,
                $COL_RATE_CREATED_MS INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ASSIGNMENTS (
                $COL_ASSIGN_KEY TEXT PRIMARY KEY,
                $COL_ASSIGN_PERSON_ID INTEGER NULL,
                $COL_ASSIGN_UPDATED_MS INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun createPaymentsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_PAYMENTS (
                $COL_PAY_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_PAY_PERSON_ID INTEGER NOT NULL,
                $COL_PAY_AMOUNT REAL NOT NULL,
                $COL_PAY_PAID_AT_MS INTEGER NOT NULL,
                $COL_PAY_METHOD TEXT NOT NULL DEFAULT 'Cash',
                $COL_PAY_NOTE TEXT NOT NULL DEFAULT '',
                $COL_PAY_CREATED_MS INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun seedDefaults(db: SQLiteDatabase) {
        val selfValues = ContentValues().apply {
            put(COL_PERSON_NAME, DEFAULT_SELF_NAME)
            put(COL_PERSON_IS_SELF, 1)
        }
        db.insertWithOnConflict(TABLE_PEOPLE, null, selfValues, SQLiteDatabase.CONFLICT_IGNORE)

        db.rawQuery("SELECT COUNT(*) FROM $TABLE_RATE_HISTORY", null).use { cursor ->
            if (cursor.moveToFirst() && cursor.getInt(0) == 0) {
                val rateValues = ContentValues().apply {
                    put(COL_RATE_EFFECTIVE_MS, 0L)
                    put(COL_RATE_PER_HOUR, DEFAULT_RATE_PER_HOUR)
                    put(COL_RATE_CREATED_MS, System.currentTimeMillis())
                }
                db.insert(TABLE_RATE_HISTORY, null, rateValues)
            }
        }
    }

    // --- People ---

    fun getAllPeople(): List<Person> {
        val result = mutableListOf<Person>()
        readableDatabase.rawQuery(
            """
            SELECT $COL_PERSON_ID, $COL_PERSON_NAME, $COL_PERSON_IS_SELF
            FROM $TABLE_PEOPLE
            ORDER BY $COL_PERSON_IS_SELF ASC, $COL_PERSON_NAME COLLATE NOCASE ASC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += Person(
                    id = cursor.getLong(0),
                    name = cursor.getString(1),
                    isSelf = cursor.getInt(2) == 1,
                )
            }
        }
        return result
    }

    fun addPerson(name: String, isSelf: Boolean = false): Person? {
        val clean = name.trim()
        if (clean.isEmpty()) return null

        readableDatabase.rawQuery(
            "SELECT $COL_PERSON_ID, $COL_PERSON_NAME, $COL_PERSON_IS_SELF FROM $TABLE_PEOPLE WHERE $COL_PERSON_NAME = ? COLLATE NOCASE",
            arrayOf(clean),
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                return Person(
                    id = cursor.getLong(0),
                    name = cursor.getString(1),
                    isSelf = cursor.getInt(2) == 1,
                )
            }
        }

        val values = ContentValues().apply {
            put(COL_PERSON_NAME, clean)
            put(COL_PERSON_IS_SELF, if (isSelf) 1 else 0)
        }
        val rowId = writableDatabase.insert(TABLE_PEOPLE, null, values)
        return if (rowId != -1L) Person(id = rowId, name = clean, isSelf = isSelf) else null
    }

    fun deletePerson(personId: Long): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        return try {
            val resetValues = ContentValues().apply {
                putNull(COL_ASSIGN_PERSON_ID)
                put(COL_ASSIGN_UPDATED_MS, System.currentTimeMillis())
            }
            db.update(
                TABLE_ASSIGNMENTS,
                resetValues,
                "$COL_ASSIGN_PERSON_ID = ?",
                arrayOf(personId.toString()),
            )
            val deleted = db.delete(
                TABLE_PEOPLE,
                "$COL_PERSON_ID = ? AND $COL_PERSON_IS_SELF = 0",
                arrayOf(personId.toString()),
            )
            db.setTransactionSuccessful()
            deleted > 0
        } finally {
            db.endTransaction()
        }
    }

    // --- Rate History ---

    fun getRateHistoryDesc(): List<RateEntry> {
        val result = mutableListOf<RateEntry>()
        readableDatabase.rawQuery(
            """
            SELECT $COL_RATE_ID, $COL_RATE_EFFECTIVE_MS, $COL_RATE_PER_HOUR, $COL_RATE_CREATED_MS
            FROM $TABLE_RATE_HISTORY
            ORDER BY $COL_RATE_EFFECTIVE_MS DESC, $COL_RATE_ID DESC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += RateEntry(
                    id = cursor.getLong(0),
                    effectiveFromMs = cursor.getLong(1),
                    ratePerHour = cursor.getDouble(2),
                    createdAtMs = cursor.getLong(3),
                )
            }
        }
        return result
    }

    fun addRate(effectiveFromMs: Long, ratePerHour: Double): RateEntry {
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put(COL_RATE_EFFECTIVE_MS, effectiveFromMs)
            put(COL_RATE_PER_HOUR, ratePerHour)
            put(COL_RATE_CREATED_MS, now)
        }
        val rowId = writableDatabase.insert(TABLE_RATE_HISTORY, null, values)
        return RateEntry(
            id = rowId,
            effectiveFromMs = effectiveFromMs,
            ratePerHour = ratePerHour,
            createdAtMs = now,
        )
    }

    // --- Session Assignments ---

    fun getAllAssignments(): Map<String, Long?> {
        val result = mutableMapOf<String, Long?>()
        readableDatabase.rawQuery(
            "SELECT $COL_ASSIGN_KEY, $COL_ASSIGN_PERSON_ID FROM $TABLE_ASSIGNMENTS",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val key = cursor.getString(0)
                val personId = if (cursor.isNull(1)) null else cursor.getLong(1)
                result[key] = personId
            }
        }
        return result
    }

    fun assignSession(sessionKey: String, personId: Long?) {
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put(COL_ASSIGN_KEY, sessionKey)
            if (personId == null) putNull(COL_ASSIGN_PERSON_ID) else put(COL_ASSIGN_PERSON_ID, personId)
            put(COL_ASSIGN_UPDATED_MS, now)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_ASSIGNMENTS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    // --- Payments Ledger ---

    fun getAllPayments(): List<PaymentRecord> {
        val result = mutableListOf<PaymentRecord>()
        readableDatabase.rawQuery(
            """
            SELECT $COL_PAY_ID, $COL_PAY_PERSON_ID, $COL_PAY_AMOUNT, $COL_PAY_PAID_AT_MS,
                   $COL_PAY_METHOD, $COL_PAY_NOTE, $COL_PAY_CREATED_MS
            FROM $TABLE_PAYMENTS
            ORDER BY $COL_PAY_PAID_AT_MS DESC, $COL_PAY_ID DESC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += PaymentRecord(
                    id = cursor.getLong(0),
                    personId = cursor.getLong(1),
                    amount = cursor.getDouble(2),
                    paidAtMs = cursor.getLong(3),
                    method = cursor.getString(4) ?: "Cash",
                    note = cursor.getString(5) ?: "",
                    createdAtMs = cursor.getLong(6),
                )
            }
        }
        return result
    }

    fun addPayment(
        personId: Long,
        amount: Double,
        paidAtMs: Long,
        method: String,
        note: String,
    ): PaymentRecord {
        val now = System.currentTimeMillis()
        val cleanMethod = method.trim().ifBlank { "Cash" }
        val cleanNote = note.trim()
        val values = ContentValues().apply {
            put(COL_PAY_PERSON_ID, personId)
            put(COL_PAY_AMOUNT, amount)
            put(COL_PAY_PAID_AT_MS, paidAtMs)
            put(COL_PAY_METHOD, cleanMethod)
            put(COL_PAY_NOTE, cleanNote)
            put(COL_PAY_CREATED_MS, now)
        }
        val rowId = writableDatabase.insert(TABLE_PAYMENTS, null, values)
        return PaymentRecord(
            id = rowId,
            personId = personId,
            amount = amount,
            paidAtMs = paidAtMs,
            method = cleanMethod,
            note = cleanNote,
            createdAtMs = now,
        )
    }

    fun updatePayment(
        id: Long,
        amount: Double,
        paidAtMs: Long,
        method: String,
        note: String,
    ): Boolean {
        val values = ContentValues().apply {
            put(COL_PAY_AMOUNT, amount)
            put(COL_PAY_PAID_AT_MS, paidAtMs)
            put(COL_PAY_METHOD, method.trim().ifBlank { "Cash" })
            put(COL_PAY_NOTE, note.trim())
        }
        return writableDatabase.update(
            TABLE_PAYMENTS,
            values,
            "$COL_PAY_ID = ?",
            arrayOf(id.toString()),
        ) > 0
    }

    fun deletePayment(id: Long): Boolean =
        writableDatabase.delete(
            TABLE_PAYMENTS,
            "$COL_PAY_ID = ?",
            arrayOf(id.toString()),
        ) > 0

    // --- Full Backup / Restore ---

    fun getAllAssignmentEntries(): List<Triple<String, Long?, Long>> {
        val result = mutableListOf<Triple<String, Long?, Long>>()
        readableDatabase.rawQuery(
            "SELECT $COL_ASSIGN_KEY, $COL_ASSIGN_PERSON_ID, $COL_ASSIGN_UPDATED_MS FROM $TABLE_ASSIGNMENTS",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val pid = if (cursor.isNull(1)) null else cursor.getLong(1)
                result += Triple(cursor.getString(0), pid, cursor.getLong(2))
            }
        }
        return result
    }

    /**
     * Atomically replaces all Hisab & Khata tables from a validated backup payload.
     */
    fun replaceAllData(
        people: List<Person>,
        rates: List<RateEntry>,
        assignments: List<Triple<String, Long?, Long>>,
        payments: List<PaymentRecord>,
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_PAYMENTS, null, null)
            db.delete(TABLE_ASSIGNMENTS, null, null)
            db.delete(TABLE_RATE_HISTORY, null, null)
            db.delete(TABLE_PEOPLE, null, null)

            people.forEach { p ->
                val cv = ContentValues().apply {
                    put(COL_PERSON_ID, p.id)
                    put(COL_PERSON_NAME, p.name)
                    put(COL_PERSON_IS_SELF, if (p.isSelf) 1 else 0)
                }
                db.insertWithOnConflict(TABLE_PEOPLE, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            rates.forEach { r ->
                val cv = ContentValues().apply {
                    if (r.id > 0L) put(COL_RATE_ID, r.id)
                    put(COL_RATE_EFFECTIVE_MS, r.effectiveFromMs)
                    put(COL_RATE_PER_HOUR, r.ratePerHour)
                    put(COL_RATE_CREATED_MS, r.createdAtMs)
                }
                db.insertWithOnConflict(TABLE_RATE_HISTORY, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            assignments.forEach { (key, personId, updatedMs) ->
                val cv = ContentValues().apply {
                    put(COL_ASSIGN_KEY, key)
                    if (personId == null) putNull(COL_ASSIGN_PERSON_ID) else put(COL_ASSIGN_PERSON_ID, personId)
                    put(COL_ASSIGN_UPDATED_MS, updatedMs)
                }
                db.insertWithOnConflict(TABLE_ASSIGNMENTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            payments.forEach { p ->
                val cv = ContentValues().apply {
                    if (p.id > 0L) put(COL_PAY_ID, p.id)
                    put(COL_PAY_PERSON_ID, p.personId)
                    put(COL_PAY_AMOUNT, p.amount)
                    put(COL_PAY_PAID_AT_MS, p.paidAtMs)
                    put(COL_PAY_METHOD, p.method.trim().ifBlank { "Cash" })
                    put(COL_PAY_NOTE, p.note.trim())
                    put(COL_PAY_CREATED_MS, p.createdAtMs)
                }
                db.insertWithOnConflict(TABLE_PAYMENTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            seedDefaults(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
