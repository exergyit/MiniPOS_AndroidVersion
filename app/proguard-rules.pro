# =============================================================================
# ChaiJunction — Phase 9 / T1-5 ProGuard / R8 keep rules.
#
# Release builds run with isMinifyEnabled = true and isShrinkResources = true
# (see app/build.gradle.kts buildTypes.release). Without these rules the
# following would break:
#   - Room: entities and DAOs are referenced by name via generated code.
#   - Hilt: generated components rely on annotation metadata at runtime.
#   - Vico: chart classes use reflection-based property access.
#   - Drive REST: google-api-client uses GSON-style reflection on model classes.
#   - Coroutines: rules required for stack-frame stability.
#
# Spec Phase 9 task T1-5: "Add keep rules for: Room entities, Hilt, Vico, Drive
# API models". These rules are intentionally broad (entire packages) to avoid
# silent breakage as the model classes change in future spec revisions.
# =============================================================================

# ---- Kotlin / Coroutines ----
-keep class kotlin.Metadata { *; }
-keepclassmembers class kotlin.Metadata { *; }
-dontwarn kotlinx.coroutines.flow.**
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}
# Keep coroutine continuations referenced by suspend functions in DAOs/Workers.
-keepclassmembers class * {
    @kotlin.coroutines.jvm.internal.DebugMetadata <methods>;
}

# ---- Room ----
-keep class androidx.room.** { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep @androidx.room.Database class * { *; }
-keep class com.chaijunction.app.data.db.entities.** { *; }
-keep class com.chaijunction.app.data.db.AppDatabase { *; }
-keep class com.chaijunction.app.data.db.dao.** { *; }
# Room generates *_Impl and *_Factory classes that must survive shrinking.
-keep class com.chaijunction.app.data.db.**_Impl { *; }
-keep class * extends androidx.room.RoomDatabase
-keepclassmembers class * extends androidx.room.RoomDatabase {
    public static ** create(...);
}

# ---- Hilt / Dagger ----
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper
-keepnames class * extends androidx.lifecycle.ViewModel
-keep,allowobfuscation @interface dagger.hilt.android.lifecycle.HiltViewModel
-keep @dagger.hilt.android.lifecycle.HiltViewModel class * { *; }
-keep class * extends androidx.hilt.work.HiltWorkerFactory
-keep @dagger.hilt.android.HiltAndroidApp class *
-keep class hilt_aggregated_deps.** { *; }
-keep class com.chaijunction.app.Hilt_* { *; }

# ---- WorkManager + HiltWorker ----
-keep @androidx.hilt.work.HiltWorker class * { *; }
-keep class androidx.work.impl.** { *; }
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}

# ---- Vico Charts ----
-keep class com.patrykandpatrick.vico.** { *; }
-dontwarn com.patrykandpatrick.vico.**

# ---- Google API Client + Drive REST ----
-keep class com.google.api.** { *; }
-keep class com.google.api.client.** { *; }
-keep class com.google.api.services.drive.** { *; }
-keep class com.google.api.services.drive.model.** { *; }
-dontwarn com.google.api.client.**
-dontwarn com.google.api.services.drive.**
# Models use @Key fields read via reflection; keep all such fields.
-keepclassmembers class * {
    @com.google.api.client.util.Key <fields>;
}

# ---- Google Sign-In / Play Services ----
-keep class com.google.android.gms.auth.** { *; }
-keep class com.google.android.gms.common.** { *; }
-dontwarn com.google.android.gms.**

# ---- HTTP transports used by google-api-client ----
-keep class com.google.api.client.http.javanet.NetHttpTransport { *; }
-keep class com.google.api.client.http.HttpTransport { *; }
-keep class com.google.api.client.json.gson.GsonFactory { *; }
-keep class com.google.api.client.json.JsonFactory { *; }
-dontwarn java.lang.invoke.StringConcatFactory

# ---- Joda-Time (transitive of google-http-client) ----
-dontwarn org.joda.time.**

# ---- AndroidX core / Compose runtime support ----
-keep class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**

# ---- Project-level: keep ViewModels (Hilt instantiation) ----
-keep class com.chaijunction.app.ui.**.*ViewModel { *; }

# ---- Project-level: keep PdfBuilder + util reflection-free, but avoid renames in stack traces ----
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ---- Timber ----
-dontwarn org.jetbrains.annotations.**
