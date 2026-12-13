# Keep ViewModels instantiated via reflection by viewModel()
-keep class com.chill.box.**ViewModel { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application);
}

# Keep enum names used for SharedPreferences / rememberSaveable serialization
-keepclassmembers enum com.chill.box.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Strip verbose debug logs in release AAB
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
    public static int i(...);
}
