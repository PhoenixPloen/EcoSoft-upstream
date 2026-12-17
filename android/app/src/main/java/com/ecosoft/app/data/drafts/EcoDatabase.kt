package com.ecosoft.app.data.drafts

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DraftReportEntity::class, CatalogCacheEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class EcoDatabase : RoomDatabase() {
    abstract fun draftReportDao(): DraftReportDao
    abstract fun catalogCacheDao(): CatalogCacheDao

    companion object {
        const val NAME = "ecosoft.db"

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE draft_reports ADD COLUMN endLatitude REAL")
                db.execSQL("ALTER TABLE draft_reports ADD COLUMN endLongitude REAL")
            }
        }

        /**
         * D6 extends the D4 draft row with retry/queue metadata. The migration
         * preserves pending reports across app upgrades (a destructive fallback
         * would silently drop the offline queue).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE draft_reports ADD COLUMN userId TEXT")
                db.execSQL("ALTER TABLE draft_reports ADD COLUMN lastErrorCode TEXT")
                db.execSQL("ALTER TABLE draft_reports ADD COLUMN attempts INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE draft_reports ADD COLUMN nextAttemptAtEpochMs INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_draft_reports_status ON draft_reports(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_draft_reports_capturedAtEpochMs ON draft_reports(capturedAtEpochMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_draft_reports_userId ON draft_reports(userId)")
            }
        }
    }
}
