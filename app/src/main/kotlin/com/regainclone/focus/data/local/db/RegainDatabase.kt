package com.regainclone.focus.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ActiveSessionEntity::class,
        FocusSessionRecordEntity::class,
        AppRuleEntity::class,
        WhitelistedChannelEntity::class,
        WebsiteRuleEntity::class,
        FocusScheduleEntity::class,
        HeldNotificationEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class RegainDatabase : RoomDatabase() {
    abstract fun activeSessionDao(): ActiveSessionDao
    abstract fun focusSessionRecordDao(): FocusSessionRecordDao
    abstract fun appRuleDao(): AppRuleDao
    abstract fun whitelistedChannelDao(): WhitelistedChannelDao
    abstract fun websiteRuleDao(): WebsiteRuleDao
    abstract fun focusScheduleDao(): FocusScheduleDao
    abstract fun heldNotificationDao(): HeldNotificationDao

    companion object {
        @Volatile
        private var INSTANCE: RegainDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE active_session ADD COLUMN dfaState TEXT NOT NULL DEFAULT 'IDLE'")
            }
        }

        fun getInstance(context: Context): RegainDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RegainDatabase::class.java,
                    "regain_clone.db"
                ).addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
