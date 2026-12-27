# Add project specific ProGuard rules here.

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers class * {
    @androidx.room.TypeConverter *;
}

# OsmDroid
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# Keep BuildConfig fields
-keep class com.fazenda.app.BuildConfig { *; }

# Coroutines
-dontwarn kotlinx.coroutines.**
