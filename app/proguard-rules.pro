# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.vibeflow.translator.data.remote.**$$serializer { *; }
-keepclassmembers class com.vibeflow.translator.data.remote.** { *** Companion; }
-keepclasseswithmembers class com.vibeflow.translator.data.remote.** { kotlinx.serialization.KSerializer serializer(...); }

# Retrofit & OkHttp
-keepattributes Signature, Exceptions, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * { @retrofit2.http.* <methods>; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**

# Room entities & database
-keep class com.vibeflow.translator.data.local.** { *; }
