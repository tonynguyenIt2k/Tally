# Keep Retrofit DTOs & Gson models for release minification
-keepattributes Signature, InnerClasses, EnclosingMethod
-keep class com.monii.moneycalendar.data.remote.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
