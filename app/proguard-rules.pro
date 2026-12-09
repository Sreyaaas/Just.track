# Keep kotlinx.serialization NavKey classes and serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.justtrack.app.**$$serializer { *; }
-keepclassmembers class com.justtrack.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.justtrack.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.justtrack.app.NavigationKeysKt { *; }
-keep class * implements androidx.navigation3.runtime.NavKey { *; }

# Keep Glance widget receivers
-keep class com.justtrack.app.widget.** { *; }

# WorkManager makes its input mergers and workers by reflection; Glance widgets draw through it.
# Without these the release build strips the constructors and widgets stay on "Loading".
-keep class * extends androidx.work.InputMerger { <init>(); }
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class androidx.work.impl.WorkDatabase_Impl { <init>(); }
-keep class androidx.glance.session.** { <init>(...); }

# The app is open source, so hiding names gains nothing, and crash reports stay readable.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
