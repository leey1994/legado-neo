# 默认混淆规则 + 项目自定义
# Room / 数据层整包保留（实体字段依赖反射与泛型）
-keep class io.legado.neo.data.** { *; }
-keepclassmembers class io.legado.neo.data.** { *; }

# Room 生成的实现依赖构造签名
-keep class * extends androidx.room.RoomDatabase { <init>(...); }
-keep class androidx.room.** { *; }
-dontwarn androidx.room.**

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Rhino：脚本执行依赖内部类名与 Messages.properties，整包保留最稳
-keep class org.mozilla.javascript.** { *; }
-dontwarn org.mozilla.javascript.**

# Kotlin 协程
-dontwarn kotlinx.coroutines.**

# 保留行号便于看崩溃栈
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
