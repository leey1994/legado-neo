# Legado Neo · release 混淆保留规则
# Room 实体由反射实例化，字段名即列名，必须整包保留。
-keep class io.legado.neo.data.** { *; }
-keep class io.legado.neo.data.source.** { *; }

# Room 生成的实现类
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**

# Coil / OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**

# 协程
-dontwarn kotlinx.coroutines.**

# 保留行号，崩溃栈才可读
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
