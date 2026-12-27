# CHILLY DERootify release ProGuard/R8 rules.

# Keep Kadb / adb protocol classes (reflection-sensitive crypto + protocol framing).
-keep class com.flyfishxu.kadb.** { *; }
-keep class org.conscrypt.** { *; }

# Keep data/model classes intact for Gson (session persistence) field name matching.
-keep class com.chilly.derootify.model.** { *; }
-keepclassmembers class com.chilly.derootify.model.** { *; }

-dontwarn org.conscrypt.**
