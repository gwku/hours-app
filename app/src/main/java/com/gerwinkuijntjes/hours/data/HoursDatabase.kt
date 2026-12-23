package com.gerwinkuijntjes.hours.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.gerwinkuijntjes.hours.R

@Database(entities = [Client::class, Visit::class, Skip::class, Vacation::class], version = 2, exportSchema = false)
abstract class HoursDatabase : RoomDatabase() {
    abstract fun hoursDao(): HoursDao

    companion object {
        /** Archiving, clients who come every so many weeks, days not worked, and vacations. */
        fun migration1To2(context: Context) = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clients ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE clients ADD COLUMN weekInterval INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE clients ADD COLUMN weekAnchor TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS vacations (id TEXT NOT NULL, " +
                        "start TEXT NOT NULL, `end` TEXT NOT NULL, PRIMARY KEY(id))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS skips (date TEXT NOT NULL, " +
                        "clientId TEXT NOT NULL, PRIMARY KEY(date, clientId))"
                )
                db.execSQL(
                    ADOPT_ORPHANED_VISITS,
                    arrayOf(context.getString(R.string.deleted_client))
                )
            }
        }

        @Volatile
        private var INSTANCE: HoursDatabase? = null

        fun getDatabase(context: Context): HoursDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    HoursDatabase::class.java,
                    "hours_database"
                ).addMigrations(migration1To2(context)).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
