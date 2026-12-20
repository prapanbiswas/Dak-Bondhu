package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TrackedParcelEntity::class, ParcelEventEntity::class],
    version = 5,
    exportSchema = false
)
abstract class DakBondhuDatabase : RoomDatabase() {
    abstract fun parcelDao(): ParcelDao

    companion object {
        @Volatile
        private var INSTANCE: DakBondhuDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE parcels ADD COLUMN trackingStage TEXT NOT NULL DEFAULT 'UNKNOWN_UPDATE'"
                )
                db.execSQL(
                    "ALTER TABLE parcel_events ADD COLUMN eventEpochMs INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE parcel_events ADD COLUMN trackingStage TEXT NOT NULL DEFAULT 'UNKNOWN_UPDATE'"
                )
            }
        }

        // Recreate tables to drop legacy outgoing columns safely across all Android API levels (26+).
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS parcels_new (
                        trackingId TEXT NOT NULL PRIMARY KEY,
                        nickname TEXT NOT NULL,
                        sendingCountryCode TEXT NOT NULL,
                        isDelivered INTEGER NOT NULL,
                        trackingStage TEXT NOT NULL,
                        latestStatus TEXT NOT NULL,
                        latestLocation TEXT NOT NULL,
                        latestEventTime TEXT NOT NULL,
                        hasFetchedOnce INTEGER NOT NULL,
                        lastUpdatedEpochMs INTEGER NOT NULL,
                        lastError TEXT,
                        rawHtml TEXT,
                        createdAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO parcels_new (
                        trackingId, nickname, sendingCountryCode, isDelivered, trackingStage,
                        latestStatus, latestLocation, latestEventTime, hasFetchedOnce,
                        lastUpdatedEpochMs, lastError, rawHtml, createdAtEpochMs
                    )
                    SELECT
                        trackingId, nickname, sendingCountryCode, isDelivered,
                        CASE trackingStage
                            WHEN 'IN_LEFT_ORIGIN' THEN 'LEFT_ORIGIN'
                            WHEN 'IN_ARRIVED_BD' THEN 'ARRIVED_IN_BANGLADESH'
                            WHEN 'IN_AT_CUSTOMS' THEN 'AT_CUSTOMS'
                            WHEN 'IN_CLEARED_CUSTOMS' THEN 'CLEARED_CUSTOMS'
                            WHEN 'IN_TRANSIT_BD' THEN 'IN_TRANSIT_BD'
                            WHEN 'IN_ARRIVED_DELIVERY_OFFICE' THEN 'ARRIVED_DELIVERY_OFFICE'
                            WHEN 'IN_OUT_FOR_DELIVERY' THEN 'OUT_FOR_DELIVERY'
                            WHEN 'IN_DELIVERED' THEN 'DELIVERED'
                            WHEN 'OUT_DELIVERED' THEN 'DELIVERED'
                            WHEN 'OUT_OUT_FOR_DELIVERY' THEN 'OUT_FOR_DELIVERY'
                            WHEN 'OUT_AT_CUSTOMS' THEN 'AT_CUSTOMS'
                            WHEN 'OUT_ARRIVED_DESTINATION' THEN 'ARRIVED_IN_BANGLADESH'
                            WHEN 'OUT_ACCEPTED' THEN 'LEFT_ORIGIN'
                            WHEN 'OUT_SORTING' THEN 'LEFT_ORIGIN'
                            WHEN 'OUT_DISPATCHED_ABROAD' THEN 'LEFT_ORIGIN'
                            WHEN 'OUT_IN_TRANSIT' THEN 'LEFT_ORIGIN'
                            ELSE trackingStage
                        END,
                        latestStatus, latestLocation, latestEventTime, hasFetchedOnce,
                        lastUpdatedEpochMs, lastError, rawHtml, createdAtEpochMs
                    FROM parcels
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE parcels")
                db.execSQL("ALTER TABLE parcels_new RENAME TO parcels")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS parcel_events_new (
                        trackingId TEXT NOT NULL,
                        eventHash TEXT NOT NULL,
                        timestampText TEXT NOT NULL,
                        eventEpochMs INTEGER NOT NULL,
                        statusText TEXT NOT NULL,
                        locationText TEXT NOT NULL,
                        trackingStage TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        discoveredAtEpochMs INTEGER NOT NULL,
                        PRIMARY KEY(trackingId, eventHash),
                        FOREIGN KEY(trackingId) REFERENCES parcels(trackingId) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO parcel_events_new (
                        trackingId, eventHash, timestampText, eventEpochMs, statusText,
                        locationText, trackingStage, sortOrder, discoveredAtEpochMs
                    )
                    SELECT
                        trackingId, eventHash, timestampText, eventEpochMs, statusText,
                        locationText,
                        CASE trackingStage
                            WHEN 'IN_LEFT_ORIGIN' THEN 'LEFT_ORIGIN'
                            WHEN 'IN_ARRIVED_BD' THEN 'ARRIVED_IN_BANGLADESH'
                            WHEN 'IN_AT_CUSTOMS' THEN 'AT_CUSTOMS'
                            WHEN 'IN_CLEARED_CUSTOMS' THEN 'CLEARED_CUSTOMS'
                            WHEN 'IN_TRANSIT_BD' THEN 'IN_TRANSIT_BD'
                            WHEN 'IN_ARRIVED_DELIVERY_OFFICE' THEN 'ARRIVED_DELIVERY_OFFICE'
                            WHEN 'IN_OUT_FOR_DELIVERY' THEN 'OUT_FOR_DELIVERY'
                            WHEN 'IN_DELIVERED' THEN 'DELIVERED'
                            WHEN 'OUT_DELIVERED' THEN 'DELIVERED'
                            WHEN 'OUT_OUT_FOR_DELIVERY' THEN 'OUT_FOR_DELIVERY'
                            WHEN 'OUT_AT_CUSTOMS' THEN 'AT_CUSTOMS'
                            WHEN 'OUT_ARRIVED_DESTINATION' THEN 'ARRIVED_IN_BANGLADESH'
                            WHEN 'OUT_ACCEPTED' THEN 'LEFT_ORIGIN'
                            WHEN 'OUT_SORTING' THEN 'LEFT_ORIGIN'
                            WHEN 'OUT_DISPATCHED_ABROAD' THEN 'LEFT_ORIGIN'
                            WHEN 'OUT_IN_TRANSIT' THEN 'LEFT_ORIGIN'
                            ELSE trackingStage
                        END,
                        sortOrder, discoveredAtEpochMs
                    FROM parcel_events
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE parcel_events")
                db.execSQL("ALTER TABLE parcel_events_new RENAME TO parcel_events")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_parcel_events_trackingId ON parcel_events(trackingId)")
            }
        }

        private fun garbageColumnPredicate(col: String): String {
            return """
                (
                    instr($col, '<') > 0 OR
                    instr($col, '>') > 0 OR
                    instr($col, '\') > 0 OR
                    instr($col, char(13)) > 0 OR
                    instr($col, char(10)) > 0 OR
                    instr($col, char(9)) > 0 OR
                    lower($col) LIKE '%&nbsp;%' OR
                    lower($col) LIKE '%&lt;%' OR
                    lower($col) LIKE '%postal update%'
                )
            """.trimIndent()
        }

        /**
         * Removes previously stored HTML/fallback-gibberish events, resets parcel refresh state
         * so the next refresh re-fetches silently like a first fetch, enforces normalized event
         * dedup keys with a unique index on (trackingId, eventHash), and fixes "Incomming" stage.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    DELETE FROM parcel_events
                    WHERE ${garbageColumnPredicate("timestampText")}
                       OR ${garbageColumnPredicate("statusText")}
                       OR ${garbageColumnPredicate("locationText")}
                       OR ${garbageColumnPredicate("trackingStage")}
                    """.trimIndent()
                )

                val parcelHasBadLatest =
                    "${garbageColumnPredicate("latestStatus")} OR " +
                        "${garbageColumnPredicate("latestLocation")} OR " +
                        garbageColumnPredicate("latestEventTime")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS parcels_new (
                        trackingId TEXT NOT NULL PRIMARY KEY,
                        nickname TEXT NOT NULL,
                        sendingCountryCode TEXT NOT NULL,
                        isDelivered INTEGER NOT NULL,
                        trackingStage TEXT NOT NULL,
                        latestStatus TEXT NOT NULL,
                        latestLocation TEXT NOT NULL,
                        latestEventTime TEXT NOT NULL,
                        hasFetchedOnce INTEGER NOT NULL,
                        lastUpdatedEpochMs INTEGER NOT NULL,
                        lastFetchedAt INTEGER NOT NULL,
                        lastNotifiedEventKey TEXT,
                        fetchState TEXT NOT NULL,
                        lastError TEXT,
                        rawHtml TEXT,
                        createdAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT INTO parcels_new (
                        trackingId, nickname, sendingCountryCode, isDelivered, trackingStage,
                        latestStatus, latestLocation, latestEventTime, hasFetchedOnce,
                        lastUpdatedEpochMs, lastFetchedAt, lastNotifiedEventKey, fetchState,
                        lastError, rawHtml, createdAtEpochMs
                    )
                    SELECT
                        trackingId,
                        nickname,
                        sendingCountryCode,
                        isDelivered,
                        CASE
                            WHEN $parcelHasBadLatest THEN 'UNKNOWN_UPDATE'
                            WHEN lower(trim(latestStatus)) IN ('incomming', 'incoming') THEN 'INCOMING'
                            WHEN trackingStage = 'ARRIVED_BD' THEN 'ARRIVED_IN_BANGLADESH'
                            ELSE trackingStage
                        END,
                        CASE WHEN $parcelHasBadLatest THEN '' ELSE latestStatus END,
                        CASE WHEN $parcelHasBadLatest THEN '' ELSE latestLocation END,
                        CASE WHEN $parcelHasBadLatest THEN '' ELSE latestEventTime END,
                        0,
                        lastUpdatedEpochMs,
                        0,
                        NULL,
                        'IDLE',
                        NULL,
                        rawHtml,
                        createdAtEpochMs
                    FROM parcels
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS parcel_events_new (
                        trackingId TEXT NOT NULL,
                        eventHash TEXT NOT NULL,
                        timestampText TEXT NOT NULL,
                        eventEpochMs INTEGER NOT NULL,
                        statusText TEXT NOT NULL,
                        locationText TEXT NOT NULL,
                        trackingStage TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        discoveredAtEpochMs INTEGER NOT NULL,
                        PRIMARY KEY(trackingId, eventHash),
                        FOREIGN KEY(trackingId) REFERENCES parcels(trackingId) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT OR IGNORE INTO parcel_events_new (
                        trackingId, eventHash, timestampText, eventEpochMs, statusText,
                        locationText, trackingStage, sortOrder, discoveredAtEpochMs
                    )
                    SELECT
                        trackingId,
                        CAST(eventEpochMs AS TEXT) || '|' || lower(trim(locationText)) || '|' || lower(trim(statusText)),
                        timestampText,
                        eventEpochMs,
                        statusText,
                        locationText,
                        CASE
                            WHEN lower(trim(statusText)) IN ('incomming', 'incoming') THEN 'INCOMING'
                            WHEN trackingStage = 'ARRIVED_BD' THEN 'ARRIVED_IN_BANGLADESH'
                            ELSE trackingStage
                        END,
                        sortOrder,
                        discoveredAtEpochMs
                    FROM parcel_events
                    """.trimIndent()
                )

                db.execSQL("DROP TABLE parcel_events")
                db.execSQL("DROP TABLE parcels")
                db.execSQL("ALTER TABLE parcels_new RENAME TO parcels")
                db.execSQL("ALTER TABLE parcel_events_new RENAME TO parcel_events")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_parcel_events_trackingId ON parcel_events(trackingId)")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_parcel_events_trackingId_eventHash ON parcel_events(trackingId, eventHash)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE parcels ADD COLUMN mailType TEXT NOT NULL DEFAULT 'INTERNATIONAL'"
                )
            }
        }

        fun getInstance(context: Context): DakBondhuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DakBondhuDatabase::class.java,
                    "dak_bondhu_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
