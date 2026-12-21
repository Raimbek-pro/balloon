# Keep Kotlin Serialization & OkHttp classes for release builds
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.balloon.vault.**$$serializer { *; }
-keepclassmembers class com.balloon.vault.** {
    *** Companion;
}
-keepclasseswithmembers class com.balloon.vault.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Tink / Security Crypto warnings
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ML Kit Text Recognition & WebKit
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-keep class com.google.mlkit.vision.text.** { *; }
-keep class androidx.webkit.** { *; }
