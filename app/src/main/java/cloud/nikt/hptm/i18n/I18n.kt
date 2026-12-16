package cloud.nikt.hptm.i18n

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * two languages, polish is the source: t("polish text") → english from [EN], or the polish text itself.
 * the language is compose state, so switching it redraws the screens right away - no activity restart.
 * outside compose (notifications, messages) it's read when the text is built.
 */
object I18n {
    /** "auto" (follow the phone), "pl" or "en" */
    var choice by mutableStateOf("auto")
        private set
    var lang by mutableStateOf(systemLang())
        private set

    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        val p = ctx.applicationContext.getSharedPreferences("screen", Context.MODE_PRIVATE)
        prefs = p
        set(p.getString("lang", "auto") ?: "auto", save = false)
    }

    fun set(choice: String, save: Boolean = true) {
        this.choice = choice
        lang = if (choice == "pl" || choice == "en") choice else systemLang()
        if (save) prefs?.edit()?.putString("lang", choice)?.apply()
    }

    val locale: Locale get() = if (lang == "pl") Locale.forLanguageTag("pl-PL") else Locale.UK

    private fun systemLang() = if (Locale.getDefault().language == "pl") "pl" else "en"
}

/** translate; {name} placeholders get filled from [vars] */
fun t(pl: String, vararg vars: Pair<String, Any?>): String {
    var s = if (I18n.lang == "en") EN[pl] ?: pl else pl
    for ((k, v) in vars) s = s.replace("{$k}", v.toString())
    return s
}
