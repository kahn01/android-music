# Durka release keep rules.
# Media3 uses reflection/service metadata for parts of its playback stack.
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# NewPipeExtractor contains service discovery and reflective metadata paths.
-keep class org.schabi.newpipe.extractor.** { *; }
-dontwarn org.schabi.newpipe.extractor.**

# Keep Kotlin metadata used by serialization and reflection consumers.
-keep class kotlin.Metadata { *; }
