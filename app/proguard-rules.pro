# Keep line numbers for readable crash stack traces (with anonymized source file)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep runtime annotations, generic signatures, and enclosing metadata (Room, Compose, Navigation, Coroutines)
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

# Enum values() / valueOf(String) used by Room entities and TrackingStage parsing
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# App entry points and Android components declared in AndroidManifest.xml
-keep class com.example.DakBondhuApp { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.service.ParcelWatchService { *; }
-keep class com.example.service.BootReceiver { *; }

# WorkManager Worker instantiated reflectively by WorkManager
-keep class com.example.service.ParcelWatchWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Room database, generated *_Impl classes, entities, and DAOs
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.db.** { *; }
-dontwarn androidx.room.paging.**

# AndroidX DataStore Preferences (protobuf lite)
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn androidx.datastore.preferences.protobuf.**

# OkHttp 4.x (optional TLS/platform integrations not bundled on Android)
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn java.lang.instrument.**

# Jsoup HTML parser
-keep class org.jsoup.nodes.** { *; }
-keep class org.jsoup.parser.** { *; }
-keep class org.jsoup.select.** { *; }
-dontwarn org.jsoup.**

# Kotlin Coroutines
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.coroutines.android.AndroidExceptionPreHandler { *; }

# Compose & Navigation runtime safety
-dontwarn androidx.compose.**
-dontwarn androidx.navigation.**
