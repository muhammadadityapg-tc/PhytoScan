package com.phytoscan.kentang.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File

class ScanDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "phytoscan_local.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_HISTORY = "scan_history"
        private const val COL_ID = "id"
        private const val COL_IMAGE_PATH = "image_path"
        private const val COL_LABEL = "label"
        private const val COL_CONFIDENCE = "confidence"
        private const val COL_ALL_SCORES = "all_scores"
        private const val COL_ADVICE = "advice"
        private const val COL_TIMESTAMP = "timestamp"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTableQuery = """
            CREATE TABLE $TABLE_HISTORY (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_IMAGE_PATH TEXT NOT NULL,
                $COL_LABEL TEXT NOT NULL,
                $COL_CONFIDENCE REAL NOT NULL,
                $COL_ALL_SCORES TEXT NOT NULL,
                $COL_ADVICE TEXT NOT NULL,
                $COL_TIMESTAMP TEXT NOT NULL
            )
        """.trimIndent()
        db.execSQL(createTableQuery)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_HISTORY")
        onCreate(db)
    }

    fun insertScan(record: ScanRecord): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_IMAGE_PATH, record.imagePath)
            put(COL_LABEL, record.label)
            put(COL_CONFIDENCE, record.confidence)
            put(COL_ALL_SCORES, record.allScores)
            put(COL_ADVICE, record.advice)
            put(COL_TIMESTAMP, record.timestamp)
        }
        return db.insert(TABLE_HISTORY, null, values)
    }

    fun getAllScans(): List<ScanRecord> {
        val list = mutableListOf<ScanRecord>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_HISTORY,
            null,
            null,
            null,
            null,
            null,
            "$COL_ID DESC"
        )

        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    ScanRecord(
                        id = it.getLong(it.getColumnIndexOrThrow(COL_ID)),
                        imagePath = it.getString(it.getColumnIndexOrThrow(COL_IMAGE_PATH)),
                        label = it.getString(it.getColumnIndexOrThrow(COL_LABEL)),
                        confidence = it.getFloat(it.getColumnIndexOrThrow(COL_CONFIDENCE)),
                        allScores = it.getString(it.getColumnIndexOrThrow(COL_ALL_SCORES)),
                        advice = it.getString(it.getColumnIndexOrThrow(COL_ADVICE)),
                        timestamp = it.getString(it.getColumnIndexOrThrow(COL_TIMESTAMP))
                    )
                )
            }
        }
        return list
    }

    fun deleteScan(record: ScanRecord) {
        val db = writableDatabase
        db.delete(TABLE_HISTORY, "$COL_ID = ?", arrayOf(record.id.toString()))
        // Hapus juga file fotonya dari penyimpanan internal agar hemat ruang
        val file = File(record.imagePath)
        if (file.exists()) {
            file.delete()
        }
    }

    fun clearAllScans() {
        val all = getAllScans()
        all.forEach { File(it.imagePath).delete() }
        writableDatabase.delete(TABLE_HISTORY, null, null)
    }
}