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

# NewPipeExtractor + Rhino JS engine + Protobuf + jsoup + nanojson
-keep class org.schabi.newpipe.** { *; }
-keep class org.mozilla.** { *; }
-keep class javax.script.** { *; }
-keep class com.grack.nanojson.** { *; }
-keep class org.jsoup.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn org.mozilla.**
-dontwarn org.jsoup.**
-dontwarn javax.annotation.**
-dontwarn javax.script.**
-dontwarn java.lang.management.**
-dontwarn org.w3c.dom.**

# OkHttp & Coil
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

# Kotlin Coroutines & Koin
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn kotlinx.coroutines.**
-dontwarn org.koin.**

# Keep BuildConfig
-keep class app.veyra.player.BuildConfig { *; }
