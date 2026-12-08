# ===== CarPlayer (拾音 Sonpick) ProGuard / R8 精简规则 =====

# 保留 Room 数据库实体和 DAO（用于持久化与数据库迁移）
-keep class com.liuyuanjun.sonpick.data.db.** { *; }
-keep class com.liuyuanjun.sonpick.model.** { *; }

# OkHttp / Okio 自带 consumer proguard rules，仅补充忽略可选依赖警告
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**

# 保留 WebDAV XML DOM 解析相关类
-keep class javax.xml.** { *; }
-keep class org.w3c.dom.** { *; }

# 保留 AndroidKeyStore 加密助手与低版本反射 API 兼容
-keep class com.liuyuanjun.sonpick.data.CredentialCipher { *; }
-dontwarn android.os.storage.StorageVolume
