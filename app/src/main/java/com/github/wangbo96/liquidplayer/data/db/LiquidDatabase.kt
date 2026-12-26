package com.github.wangbo96.liquidplayer.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Liquid Player 主本地数据库（Room + KSP）。
 * 包含 6 张视频业务核心表：AllMedias、PlayHistory、PlayList、PlayListItem、VaultVideo、VaultFolder。
 */
@Database(
    entities = [
        MediaEntity::class,
        PlayHistoryEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        VaultVideoEntity::class,
        VaultFolderEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class LiquidDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun playHistoryDao(): PlayHistoryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun vaultVideoDao(): VaultVideoDao
    abstract fun vaultFolderDao(): VaultFolderDao

    companion object {
        private const val DATABASE_NAME = "liquid_player.db"

        /**
         * 版本 1 升级至版本 2 无损迁移：
         * 新增保险箱文件夹表 `VaultFolder`，并为 `VaultVideo` 补充可空 `folderId` 列与索引，
         * 确保已有用户的私密视频、播放历史与片单数据完整保留。
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `VaultFolder` (
                        `folderId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `parentFolderId` TEXT,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`folderId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_VaultFolder_parentFolderId` ON `VaultFolder` (`parentFolderId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_VaultFolder_updatedAtMs` ON `VaultFolder` (`updatedAtMs`)"
                )
                db.execSQL("ALTER TABLE `VaultVideo` ADD COLUMN `folderId` TEXT")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_VaultVideo_folderId` ON `VaultVideo` (`folderId`)"
                )
            }
        }

        /**
         * 版本 2 升级至版本 3 无损迁移：
         * 为 `VaultVideo` 补充 `storagePath` 字段以记录 `.LiquidPlayer/.privateFolder/` 下的绝对路径，
         * 既有记录默认为空字符串，运行时自动回退至旧版 `filesDir/vault/<encryptedFileName>`。
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `VaultVideo` ADD COLUMN `storagePath` TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * 版本 3 升级至版本 4 无损迁移：
         * 为 `AllMedias` 补充 `customCoverPath` 与 `customCoverUpdatedAtMs`，记录用户手动选取的视频封面。
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `AllMedias` ADD COLUMN `customCoverPath` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `AllMedias` ADD COLUMN `customCoverUpdatedAtMs` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * 版本 4 升级至版本 5 无损迁移：
         * 为 `PlayHistory` 与 `VaultVideo` 补充双指缩放比例及归一化平移偏移列，
         * 用于按单个视频独立记忆画面缩放与位置。
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `PlayHistory` ADD COLUMN `zoomScale` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `PlayHistory` ADD COLUMN `zoomOffsetX` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `PlayHistory` ADD COLUMN `zoomOffsetY` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `VaultVideo` ADD COLUMN `zoomScale` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `VaultVideo` ADD COLUMN `zoomOffsetX` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `VaultVideo` ADD COLUMN `zoomOffsetY` REAL NOT NULL DEFAULT 0.0")
            }
        }

        @Volatile
        private var instance: LiquidDatabase? = null

        /**
         * 获取全局单例数据库实例（始终使用 applicationContext，避免持有 Activity 引用泄漏）。
         */
        fun getInstance(context: Context): LiquidDatabase {
            val existing = instance
            if (existing != null) {
                return existing
            }
            return synchronized(this) {
                val doubleChecked = instance
                if (doubleChecked != null) {
                    doubleChecked
                } else {
                    Room.databaseBuilder(
                        context.applicationContext,
                        LiquidDatabase::class.java,
                        DATABASE_NAME
                    )
                        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                        .fallbackToDestructiveMigration()
                        .build()
                        .also { instance = it }
                }
            }
        }
    }
}
