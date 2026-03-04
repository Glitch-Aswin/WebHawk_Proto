# WebHawk – ProGuard rules
# Keep the AccessibilityService so the system can bind it by name
-keep class com.webhawk.app.accessibility.UrlMonitorService { *; }

# Keep the warning Activity
-keep class com.webhawk.app.ui.WarningActivity { *; }

# Firebase / Firestore – keep model classes
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }

# Kotlin data classes used for Firestore serialisation
-keep class com.webhawk.app.logging.RedirectEvent { *; }

# Prevent stripping of Kotlin metadata
-keep class kotlin.Metadata { *; }
