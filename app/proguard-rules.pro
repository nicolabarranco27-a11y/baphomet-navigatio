# Baphomet Navigatio - ProGuard/R8 Rules

# ── JavascriptInterface (si se usa en el futuro) ────────────────────
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# ── WebViews: conservar métodos usados por WebSettings/WebViewClient ─
-keepclassmembers class * extends android.webkit.WebChromeClient {
    public <methods>;
}
-keepclassmembers class * extends android.webkit.WebViewClient {
    public <methods>;
}

# ── Compose ────────────────────────────────────────────────────────
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# ── Hilt / Dagger ──────────────────────────────────────────────────
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.lifecycle.HiltViewModel { *; }
-dontwarn dagger.hilt.**

# ── kotlinx.serialization / org.json (usado en PreferencesRepository)
-keepclassmembers class * {
    public <init>(org.json.JSONObject);
}
-keep class org.json.** { *; }

# ── Enumeraciones usadas en persistencia (name()/valueOf) ──────────
-keepclassmembers enum com.estalingradocorp.baphomet.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.estalingradocorp.baphomet.ui.browser.SearchEngine
-keep class com.estalingradocorp.baphomet.ui.browser.ThemeMode
-keep class com.estalingradocorp.baphomet.core.privacy.AdBlockEngine$DomainType
-keep class com.estalingradocorp.baphomet.ui.browser.HistoryEntry { *; }
-keep class com.estalingradocorp.baphomet.ui.browser.Favorite { *; }
-keep class com.estalingradocorp.baphomet.ui.browser.BrowserTab { *; }

# ── Modelo de datos serializado con org.json ───────────────────────
-keepclassmembers class com.estalingradocorp.baphomet.ui.browser.HistoryEntry {
    <fields>;
    <init>(...);
}
-keepclassmembers class com.estalingradocorp.baphomet.ui.browser.BrowserTab {
    <fields>;
    <init>(...);
}
-keepclassmembers class com.estalingradocorp.baphomet.ui.browser.Favorite {
    <fields>;
    <init>(...);
}

# ── DataStore ──────────────────────────────────────────────────────
-keep class androidx.datastore.** { *; }
-dontwarn androidx.datastore.**

# ── Coroutines ─────────────────────────────────────────────────────
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }

# ── Genérico: conservar signature/annotations para reflective checks ─
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

# ── No warn de clases de framework opcionales ──────────────────────
-dontwarn android.webkit.**
-dontwarn java.lang.invoke.**
