# Точка входа модуля не должна вырезаться shrinker'ом:
-keep class com.pinghoust.ModuleMain { *; }
-keep class com.pinghoust.hooks.** { *; }
-keep class com.pinghoust.ConfigProvider { *; }
# libxposed
-keep class io.github.libxposed.api.** { *; }
-dontwarn io.github.libxposed.**
