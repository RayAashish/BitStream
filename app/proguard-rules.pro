# libmpv JNI bridge and reflection callbacks invoked from native code
-keep class dev.jdtech.mpv.** { *; }
-keep interface dev.jdtech.mpv.** { *; }
-keepclassmembers class dev.jdtech.mpv.MPVLib {
    native <methods>;
    public void event*(...);
    public void logMessage(...);
}

# Room entities and generated classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class app.veyra.player.data.db.** { *; }

# JCIFS-NG / SMB reflection & BouncyCastle
-keep class jcifs.** { *; }
-dontwarn jcifs.**
-dontwarn org.bouncycastle.**
-dontwarn org.slf4j.**
-dontwarn javax.naming.**
-dontwarn javax.servlet.**
-dontwarn java.beans.**

# Kotlin Coroutines & Koin
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn kotlinx.coroutines.**
-dontwarn org.koin.**

# Keep BuildConfig
-keep class app.veyra.player.BuildConfig { *; }
