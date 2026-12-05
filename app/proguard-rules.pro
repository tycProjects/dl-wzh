# Required JNI rule from the project specification:
-keepclasseswithmembernames class * { native <methods>; }

# The native entry point is exported by its fully qualified JNI name, and C++
# calls nativeKillProcess() by name. Keep this class and its members unchanged.
-keep class com.example.fortress.MainActivity { *; }
