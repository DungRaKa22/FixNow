# FixNow R8 / ProGuard Release Rules

# Preserve line numbers and source file names for crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve generic signatures, annotations, and inner-class metadata for Gson, Firestore, and Room
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Preserve @androidx.annotation.Keep classes and members
-keep @androidx.annotation.Keep class * {
    *;
}
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve all FixNow POJOs for Firestore & Gson reflection
-keep class com.fixnow.app.data.model.** {
    public <init>(...);
    <fields>;
    <methods>;
}

# Preserve ViewBinding classes
-keep class com.fixnow.app.databinding.* { *; }
-keep class com.fixnow.app.databinding.** { *; }

# Preserve ViewModel constructors created via ViewModelProvider reflection
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}

# Firebase Firestore & Auth & Google Play Services & Credential Manager
-keep class com.google.firebase.** { *; }
-keepclassmembers class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**

# Gson
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-dontwarn com.google.gson.**

# Room Database
-keep class androidx.room.** { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep @androidx.room.Database class * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.fixnow.app.data.local.** { *; }
-dontwarn androidx.room.**

# OkHttp3 & Okio
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-keep class okio.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Cloudinary
-keep class com.cloudinary.** { *; }
-dontwarn com.cloudinary.**

# GeoFire
-keep class com.firebase.geofire.** { *; }
-dontwarn com.firebase.geofire.**

# OpenStreetMap (osmdroid)
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# Glide
-keep class com.bumptech.glide.** { *; }
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class * extends com.bumptech.glide.module.AppGlideModule {
    <init>(...);
}
-dontwarn com.bumptech.glide.**
