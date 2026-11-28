# Keep Kotlinx Serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.notch.app.sync.**$$serializer { *; }
-keepclassmembers class com.notch.app.sync.** {
    *** Companion;
}
-keepclasseswithmembers class com.notch.app.sync.** {
    kotlinx.serialization.KSerializer serializer(...);
}
