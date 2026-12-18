# Точки входа и хуки не вырезать shrinker'ом:
-keep class com.pinghoust.ModuleMain { *; }
-keep class com.pinghoust.HookInstaller { *; }
-keep class com.pinghoust.hooks.** { *; }
-keep class com.pinghoust.dex.** { *; }
# DexKit (нативная библиотека и JNI-классы)
-keep class org.luckypray.dexkit.** { *; }
-dontwarn org.luckypray.dexkit.**
-keep class com.pinghoust.ConfigProvider { *; }
# libxposed
-keep class io.github.libxposed.api.** { *; }
-dontwarn io.github.libxposed.**
