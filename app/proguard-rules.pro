# GlassOS 18 ProGuard / R8 Keep Rules

-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses
-keepattributes EnclosingMethod

# Kotlinx Serialization
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-dontwarn kotlinx.serialization.json.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.glassos.**$$serializer { *; }
-keepclassmembers class com.glassos.** {
    *** Companion;
}
-keepclasseswithmembers class com.glassos.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Moshi & Retrofit
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}
-keep class com.glassos.wallpaper.api.** { *; }
-dontwarn retrofit2.**
-keepattributes Exceptions
-keepclassmembers interface * {
    @retrofit2.http.* <methods>;
}

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# GlassLiveWallpaperService & AccessibilityService & AppWidgetHost
-keep public class com.glassos.wallpaper.GlassLiveWallpaperService { *; }
-keep public class com.glassos.access.GlassAccessibilityService { *; }
-keep public class com.glassos.overlay.OverlayService { *; }
-keep public class com.glassos.icons.IconPackProvider { *; }
