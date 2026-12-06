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

# Reminder enum names are persisted (SQLite columns, DataStore, backup JSON) and
# resolved with valueOf(name), so the constants must not be renamed.
-keepclassmembers enum com.nvllz.notifsy.data.** {
    <fields>;
}

# Referenced only by android:backupAgent; the backup framework instantiates it
# reflectively, so keep the class name and its overrides.
-keep class com.nvllz.notifsy.backup.NotifsyBackupAgent { *; }