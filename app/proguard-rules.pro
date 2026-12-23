-keep class com.maabhajan.app.data.model.** { *; }
-keepattributes *Annotation*, Signature
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
