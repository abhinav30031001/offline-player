-keep class com.maabhajan.app.data.model.** { *; }
-keep class com.maabhajan.app.data.local.BhajanLibraryStore$CatalogEnvelope { *; }
-keepattributes *Annotation*, Signature
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
