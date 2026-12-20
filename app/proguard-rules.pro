# Keep readable line numbers and sanitized source file names for Play Console crash symbolication
# (upload app/build/outputs/mapping/release/mapping.txt with your release).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Media3, Room, Coroutines, OkHttp, Coil, and Compose ship their own consumer ProGuard rules.
# Do not add blanket -keep rules for androidx.media3.** or they defeat R8 shrinking.
