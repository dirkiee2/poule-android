# Rhino gebruikt reflectie voor ingebouwde JavaScript-types
-keep class org.mozilla.javascript.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**
-dontwarn java.lang.invoke.**
-dontwarn javax.script.**
