# Keep MCP/serialization metadata when minifying.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.tumbil.**$$serializer { *; }
-keepclassmembers class com.tumbil.** {
    *** Companion;
}
-keepclasseswithmembers class com.tumbil.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# WebView JavaScript bridge.
-keepclassmembers class com.tumbil.app.marketplace.** {
    @android.webkit.JavascriptInterface <methods>;
}

# Tink (via security-crypto) references compile-only errorprone annotations.
-dontwarn com.google.errorprone.annotations.**
