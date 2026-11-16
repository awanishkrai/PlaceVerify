package com.placeverify.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.placeverify.data.local.converters.RoomConverters
import com.placeverify.data.local.dao.ApplicationDao
import com.placeverify.data.local.dao.PostDao
import com.placeverify.data.local.entities.ApplicationEntity
import com.placeverify.data.local.entities.PostEntity

@Database(
    entities = [PostEntity::class, ApplicationEntity::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(RoomConverters::class)
abstract class PlaceVerifyDatabase : RoomDatabase() {
    abstract fun postDao(): PostDao
    abstract fun applicationDao(): ApplicationDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `applications` (
                        `postId` TEXT NOT NULL,
                        `id` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `company` TEXT,
                        `role` TEXT,
                        `deadline` TEXT,
                        `verdict` TEXT NOT NULL,
                        `score` INTEGER NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `pendingAction` TEXT NOT NULL,
                        PRIMARY KEY(`postId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_applications_postId` ON `applications` (`postId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_applications_status` ON `applications` (`status`)")
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `applications` (
                        `postId`, `id`, `status`, `note`, `company`, `role`, `deadline`, `verdict`, `score`, `updatedAt`, `createdAt`, `pendingAction`
                    )
                    SELECT `id`, `id`, 'saved', '', `company`, `role`, `deadline`, `verdict`, `score`, `createdAt`, `createdAt`, 'NONE'
                    FROM `posts`
                    WHERE `isBookmarked` = 1
                    """.trimIndent()
                )
            }
        }
    }
}
