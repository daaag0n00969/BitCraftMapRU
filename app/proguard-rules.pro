-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontwarn kotlinx.serialization.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn coil3.**

-keep class io.bitcraftmap.ru.** { *; }
-keep class io.bitcraftmap.ru.BuildConfig { *; }
-keep class * extends androidx.room.RoomDatabase
-keep class * implements androidx.room.RoomDatabase
-keepclassmembers class io.bitcraftmap.ru.** {
    *** Companion;
}

-keep class kotlinx.serialization.** { *; }
-keepclassmembers class kotlinx.serialization.json.** { *; }
