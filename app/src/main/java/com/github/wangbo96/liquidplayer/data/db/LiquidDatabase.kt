package com.github.wangbo96.liquidplayer.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Liquid Player 主本地数据库（Room + KSP）。
 * 包含 5 张视频业务核心表：AllMedias、PlayHistory、PlayList、PlayListItem、VaultVideo。
 */
@Database(
    entities = [
        MediaEntity::class,
        PlayHistoryEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        VaultVideoEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class LiquidDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun playHistoryDao(): PlayHistoryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun vaultVideoDao(): VaultVideoDao

    companion object {
        private const val DATABASE_NAME = "liquid_player.db"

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
                        .fallbackToDestructiveMigration()
                        .build()
                        .also { instance = it }
                }
            }
        }
    }
}
