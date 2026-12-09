# Keep line numbers so release stack traces can be read (mapping file is produced by the build).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Picasso 2.5.x references OkHttp classes that are optional at runtime.
-dontwarn com.squareup.okhttp.**
