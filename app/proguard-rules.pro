# WireGuard tunnel library
-keep class com.wireguard.** { *; }
-keep class com.go.** { *; }
-dontwarn com.wireguard.**
-dontwarn java.lang.management.**
-dontwarn org.slf4j.**
# Tink / security-crypto annotation-only references
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn javax.annotation.concurrent.**
-dontwarn com.google.api.client.**
-dontwarn org.joda.time.**
# Keep Room entities
-keep class com.aimobix.plus.data.logs.ConnectionLogEntity { *; }
