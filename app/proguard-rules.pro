-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Kotlinx Serialization (R8 Full Mode safe)
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keep @kotlinx.serialization.Serializable class com.northfield.leasehawk.domain.** { *; }
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.northfield.leasehawk.**$$serializer { *; }
-keepclassmembers class com.northfield.leasehawk.** { *** Companion; }
-keepclasseswithmembers class com.northfield.leasehawk.** { kotlinx.serialization.KSerializer serializer(...); }

# Room Entities & Database (R8 Full Mode constructor keep)
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Google Play Billing v8
-keep class com.android.billingclient.api.** { *; }

# Firebase AI Logic, Auth & Firestore
-keepclassmembers class com.northfield.leasehawk.data.sync.** { *; }
-keepclassmembers class com.northfield.leasehawk.data.ai.** { *; }

# Glance Widgets
-keep class com.northfield.leasehawk.widget.** { *; }
