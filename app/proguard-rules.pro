# Add project specific ProGuard rules here.
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses
-keepclassmembers class * { @kotlinx.serialization.SerialName <fields>; }
-keep,allowobfuscation,allowshrinking class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**
-keepclassmembers class com.stremio.player.data.model.** { *; }
-keep class com.stremio.player.data.model.** { *; }
-keepclassmembers,allowshrinking,allowobfuscation class kotlinx.serialization.json.** { *; }
# Media3
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
