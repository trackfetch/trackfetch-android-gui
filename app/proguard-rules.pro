# Chaquopy loads Python modules and calls back into Kotlin reflectively.
-keep class com.chaquo.python.** { *; }
-keep class com.trackfetch.android.** { *; }
-keep class com.trackfetch.android.engine.PythonEngine$EventSink { *; }
-keep class kotlin.jvm.functions.** { *; }

# Chaquopy/Android optional references that are not shipped.
-dontwarn org.slf4j.**
-dontwarn org.jetbrains.annotations.**
-dontwarn java.awt.**
-dontwarn javax.**
