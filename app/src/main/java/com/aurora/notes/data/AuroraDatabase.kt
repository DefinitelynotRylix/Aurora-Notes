package com.aurora.notes.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.aurora.notes.model.InkPage
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.Note

@Database(entities = [Note::class, InkPage::class, InkStroke::class], version = 10, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AuroraDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun inkDao(): InkDao

    companion object {
        @Volatile
        private var INSTANCE: AuroraDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cursor = db.query("PRAGMA table_info(`notes`)")
                var hasStyleSpansColumn = false
                try {
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0 && cursor.getString(nameIndex) == "styleSpansJson") {
                            hasStyleSpansColumn = true
                            break
                        }
                    }
                } finally {
                    cursor.close()
                }
                if (!hasStyleSpansColumn) {
                    db.execSQL("ALTER TABLE `notes` ADD COLUMN `styleSpansJson` TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cursor = db.query("PRAGMA table_info(`notes`)")
                var hasArchivedColumn = false
                try {
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0 && cursor.getString(nameIndex) == "isArchived") {
                            hasArchivedColumn = true
                            break
                        }
                    }
                } finally {
                    cursor.close()
                }
                if (!hasArchivedColumn) {
                    db.execSQL("ALTER TABLE `notes` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cursor = db.query("PRAGMA table_info(`notes`)")
                var hasImagesColumn = false
                try {
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0 && cursor.getString(nameIndex) == "images") {
                            hasImagesColumn = true
                            break
                        }
                    }
                } finally {
                    cursor.close()
                }
                if (!hasImagesColumn) {
                    db.execSQL("ALTER TABLE `notes` ADD COLUMN `images` TEXT NOT NULL DEFAULT '[]'")
                }
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cursor = db.query("PRAGMA table_info(`notes`)")
                var hasSortOrderColumn = false
                try {
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0 && cursor.getString(nameIndex) == "sortOrder") {
                            hasSortOrderColumn = true
                            break
                        }
                    }
                } finally {
                    cursor.close()
                }
                if (!hasSortOrderColumn) {
                    db.execSQL("ALTER TABLE `notes` ADD COLUMN `sortOrder` INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cursor = db.query("PRAGMA table_info(`notes`)")
                var hasNoteTypeColumn = false
                try {
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0 && cursor.getString(nameIndex) == "noteType") {
                            hasNoteTypeColumn = true
                            break
                        }
                    }
                } finally {
                    cursor.close()
                }
                if (!hasNoteTypeColumn) {
                    db.execSQL("ALTER TABLE `notes` ADD COLUMN `noteType` TEXT NOT NULL DEFAULT 'TEXT'")
                }
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_noteType` ON `notes` (`noteType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_updatedAt` ON `notes` (`updatedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `inkPages` (
                        `id` TEXT NOT NULL,
                        `noteId` TEXT NOT NULL,
                        `pageIndex` INTEGER NOT NULL,
                        `background` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `previewPng` BLOB,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_inkPages_noteId` ON `inkPages` (`noteId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `inkStrokes` (
                        `id` TEXT NOT NULL,
                        `pageId` TEXT NOT NULL,
                        `zOrder` INTEGER NOT NULL,
                        `tool` TEXT NOT NULL,
                        `colorArgb` INTEGER NOT NULL,
                        `baseWidthPx` REAL NOT NULL,
                        `isErased` INTEGER NOT NULL,
                        `points` BLOB NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`pageId`) REFERENCES `inkPages`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_inkStrokes_pageId` ON `inkStrokes` (`pageId`)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cursor = db.query("PRAGMA table_info(`notes`)")
                var hasHiddenColumn = false
                try {
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0 && cursor.getString(nameIndex) == "isHidden") {
                            hasHiddenColumn = true
                            break
                        }
                    }
                } finally {
                    cursor.close()
                }
                if (!hasHiddenColumn) {
                    db.execSQL("ALTER TABLE `notes` ADD COLUMN `isHidden` INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cursor = db.query("PRAGMA table_info(`notes`)")
                var hasCardColorColumn = false
                try {
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0 && cursor.getString(nameIndex) == "cardColor") {
                            hasCardColorColumn = true
                            break
                        }
                    }
                } finally {
                    cursor.close()
                }
                if (!hasCardColorColumn) {
                    db.execSQL("ALTER TABLE `notes` ADD COLUMN `cardColor` TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cursor = db.query("PRAGMA table_info(`notes`)")
                var hasReminderAt = false
                var hasReminderRepeat = false
                try {
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0) {
                            when (cursor.getString(nameIndex)) {
                                "reminderAt" -> hasReminderAt = true
                                "reminderRepeat" -> hasReminderRepeat = true
                            }
                        }
                    }
                } finally {
                    cursor.close()
                }
                if (!hasReminderAt) {
                    db.execSQL("ALTER TABLE `notes` ADD COLUMN `reminderAt` INTEGER")
                }
                if (!hasReminderRepeat) {
                    db.execSQL("ALTER TABLE `notes` ADD COLUMN `reminderRepeat` TEXT NOT NULL DEFAULT 'none'")
                }
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cursor = db.query("PRAGMA table_info(`notes`)")
                var hasNoteThemeColumn = false
                try {
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0 && cursor.getString(nameIndex) == "noteTheme") {
                            hasNoteThemeColumn = true
                            break
                        }
                    }
                } finally {
                    cursor.close()
                }
                if (!hasNoteThemeColumn) {
                    db.execSQL("ALTER TABLE `notes` ADD COLUMN `noteTheme` TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        fun getDatabase(context: Context): AuroraDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AuroraDatabase::class.java,
                    "aurora_notes.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10
                    )
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

