# Tachyon R8 rules. The core uses no reflection, so no keep rules are needed for it.
-allowaccessmodification
-repackageclasses

# Strip verbose/debug/info logging from release builds (warnings and errors stay).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
