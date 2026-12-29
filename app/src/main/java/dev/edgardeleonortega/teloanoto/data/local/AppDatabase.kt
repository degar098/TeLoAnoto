package dev.edgardeleonortega.teloanoto.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [NoteEntity::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao

    companion object {
        /** Pinned notes. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `pinnedAt` INTEGER")
            }
        }

        /** Trash, repeating reminders, snooze and task notices. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `repeats` TEXT")
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `repeatFrom` INTEGER")
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `snoozeUntil` INTEGER")
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `noticeDays` INTEGER")
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `noticeMinutes` INTEGER")
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `noticedAt` INTEGER")
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "teloanoto.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
