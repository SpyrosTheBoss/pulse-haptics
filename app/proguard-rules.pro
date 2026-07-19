# Room, Media3 and kotlinx.serialization ship their own consumer rules.
# Keep haptic timeline models for reflection-free kotlinx.serialization.
-keepclassmembers class com.pulse.haptics.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.pulse.haptics.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
