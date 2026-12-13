# Keep the JavaScript bridge: R8 must not rename/strip it, or JS calls into it silently fail.
-keepclassmembers class com.nd.truexpy.MainActivity$AndroidDownloadBridge {
    public *;
}
-keep public class com.nd.truexpy.MainActivity$AndroidDownloadBridge {
    public *;
}
