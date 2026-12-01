# Regole ProGuard per Kotlinx Serialization & Supabase
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.rankly.app.domain.model.**$$serializer { *; }
-keepclassmembers class com.rankly.app.domain.model.** {
    *** Companion;
}
