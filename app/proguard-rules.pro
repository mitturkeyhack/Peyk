-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class **$$serializer { *; }
-keep,includedescriptorclasses class com.erkam.peyk.**$$serializer { *; }
-keepclassmembers class com.erkam.peyk.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }
-keep class io.livekit.** { *; }
-keep class livekit.** { *; }
-keep class org.webrtc.** { *; }
-dontwarn org.slf4j.**
-dontwarn io.ktor.**
-dontwarn java.lang.management.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
# Please add these rules to your existing keep rules in order to suppress warnings.
# This is generated automatically by the Android Gradle plugin.
-dontwarn livekit.org.jni_zero.JniZeroJni
-keep class livekit.org.** { *; }
