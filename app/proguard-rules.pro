# Names are kept so that a crash report can be read
-dontobfuscate
# Called from native code
-keep class com.google.ai.edge.litertlm.** { *; }
# PDF reading loads some parts by name
-keep class com.tom_roush.** { *; }
-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**
