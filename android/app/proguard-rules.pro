# Keep attributes needed by Hilt, Room, Retrofit, Gson, Coroutines, and Firebase
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*

# App domain models, Room entities, DAOs, database implementation, and Retrofit DTOs
-keep class com.monii.moneycalendar.data.local.** { *; }
-keep class com.monii.moneycalendar.data.remote.** { *; }
-keep class com.monii.moneycalendar.data.service.** { *; }
-keep class com.monii.moneycalendar.domain.model.** { *; }
-keep class com.monii.moneycalendar.presentation.navigation.MoniiRoute { *; }
-keep class com.monii.moneycalendar.util.** { *; }
-keep class com.monii.moneycalendar.widget.** { *; }

# Hilt & Dagger generated classes
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
-keep @dagger.hilt.android.HiltAndroidApp class * { *; }
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }
-keep @dagger.hilt.android.lifecycle.HiltViewModel class * { *; }
-keep class **_HiltModules* { *; }
-keep class **_Factory { *; }
-keep class **_MembersInjector { *; }
-keep class **Dagger* { *; }
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Room generated implementations
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# Retrofit & OkHttp & Gson
-dontwarn okhttp3.**
-dontwarn okio.**
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Firebase Auth, Firestore, Play Services, Credential Manager
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn io.grpc.**
-dontwarn javax.naming.**

# CameraX
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# osmdroid OpenStreetMap
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
-keep public class org.osmdroid.views.MapView {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Guava optional compile-only annotations (prevents R8 missing class errors in release builds)
-dontwarn com.google.j2objc.annotations.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn org.checkerframework.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
