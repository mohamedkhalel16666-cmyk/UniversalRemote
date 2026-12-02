# Keep Kotlinx Serialization models for OTA Codepack Sync
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keep,includedescriptorclasses class com.universalremote.global.core.database.**$$serializer { *; }
-keepclassmembers class com.universalremote.global.core.database.** {
    *** Companion;
}

# Keep Room Entities and Database
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }

# Keep OkHttp / WebSocket drivers
-dontwarn okhttp3.**
-dontwarn okio.**
