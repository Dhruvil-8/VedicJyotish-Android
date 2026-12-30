# Gson rules to preserve reflection and annotations
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Keep our API data models and Gson-persisted profile/city classes from being obfuscated
-keep class com.example.vedicjyotish.data.models.** { *; }
-keep class com.example.vedicjyotish.data.astrology.SavedBirthProfile { *; }
-keep class com.example.vedicjyotish.data.astrology.ProfileStore$RecentCity { *; }

# Keep UniFFI & JNA bindings for libjyotish_ffi.so
-keep class uniffi.jyotish_ffi.** { *; }
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { *; }
-dontwarn com.sun.jna.**
