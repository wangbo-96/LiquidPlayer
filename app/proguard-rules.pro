# Liquid Player R8 / ProGuard 规则
-dontobfuscate

# Kotlin 协程精简优化
-assumenosideeffects class kotlinx.coroutines.internal.MainDispatcherLoader {
    boolean FAST_SERVICE_LOADER_ENABLED return false;
}
-assumenosideeffects class kotlinx.coroutines.internal.FastServiceLoaderKt {
    boolean ANDROID_DETECTED return true;
}
-keep class kotlinx.coroutines.android.AndroidDispatcherFactory { *; }
-assumenosideeffects class kotlinx.coroutines.internal.MainDispatchersKt {
    boolean SUPPORT_MISSING return false;
}

# 保留 Media3 与 NextLib FFmpeg JNI 反射入口
-keep class io.github.anilbeesetti.nextlib.** { *; }
-keep class androidx.media3.** { *; }

# 保留 Room 数据库实体与生成代码
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep class com.github.wangbo96.liquidplayer.data.db.** { *; }

# 保留 Biometric 提示相关回调
-keep class androidx.biometric.** { *; }
