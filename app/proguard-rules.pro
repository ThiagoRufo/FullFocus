-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.fullfocus.app.model.**$$serializer { *; }
-keepclassmembers class com.fullfocus.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.fullfocus.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
