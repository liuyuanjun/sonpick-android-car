# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# ===== CarPlayer (拾音 Sonpick) ProGuard 规则 =====

# 保留 Room 数据库实体和 DAO
-keep class com.example.data.db.** { *; }
-keep class com.example.model.** { *; }

# 保留 OkHttp / Retrofit
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# 保留 Moshi JSON 解析
-keep class com.squareup.moshi.** { *; }
-keepclassmembers class ** {
    @com.squareup.moshi.Json <fields>;
}

# 保留 Coil 图片加载
-keep class coil.** { *; }

# 保留 WebDAV XML 解析
-keep class javax.xml.** { *; }
-keep class org.w3c.dom.** { *; }

# 保留 AndroidKeyStore 加密
-keep class com.example.data.CredentialCipher { *; }

# 保留 Firebase
-keep class com.google.firebase.** { *; }

# Compose 保留
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**
