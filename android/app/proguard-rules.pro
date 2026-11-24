-keep class com.stellartimelock.write.** { *; }
-keep class com.rtfparserkit.** { *; }
# rtfparserkit's RtfDumpListener (debug-only, unused) references javax.xml.stream, which Android lacks.
-dontwarn javax.xml.stream.**
