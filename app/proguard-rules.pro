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
