package pl.aurora.guard

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** Wspolny wyglad: domyslnie "Aurora" (ciemny granat, turkus -> fiolet -> roz), opcjonalnie Material You (kolory z systemu Android 12+, jasny/ciemny wg systemu). */
object Ui {
    private class Pal(
        val bg1: Int, val bg2: Int, val bg3: Int, val cardFill: Int, val cardStroke: Int, val inputFill: Int, val inputStroke: Int,
        val ink: Int, val ink2: Int, val primary: Int, val secondary: Int, val tertiary: Int, val onPrimary: Int,
        val ok: Int, val bad: Int, val warn: Int, val onStatus: Int, val dark: Boolean, val material: Boolean
    )

    private fun aurora() = Pal(
        Color.parseColor("#060A18"), Color.parseColor("#0A1230"), Color.parseColor("#170C30"), Color.parseColor("#14FFFFFF"), Color.parseColor("#22FFFFFF"),
        Color.parseColor("#1AFFFFFF"), Color.parseColor("#26FFFFFF"), Color.parseColor("#EEF2FF"), Color.parseColor("#94A3C4"),
        Color.parseColor("#67E8F9"), Color.parseColor("#A78BFA"), Color.parseColor("#F472B6"), Color.parseColor("#07131F"),
        Color.parseColor("#34D399"), Color.parseColor("#FB7185"), Color.parseColor("#FBBF24"), Color.parseColor("#07131F"), true, false
    )

    /** Material You: kolory dynamiczne (Android 12+, android.R.color.system_*), a na starszych systemach bazowa paleta Material 3. */
    private fun material(ctx: Context): Pal {
        val night = (ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val dyn = android.os.Build.VERSION.SDK_INT >= 31
        fun c(id: Int, fb: Long): Int = if (dyn) ctx.getColor(id) else fb.toInt()
        return if (night) {
            val bg = c(android.R.color.system_neutral1_900, 0xFF141218)
            Pal(bg, bg, bg, c(android.R.color.system_neutral1_800, 0xFF2B2930), 0, c(android.R.color.system_neutral1_700, 0xFF36343B), c(android.R.color.system_neutral2_500, 0xFF938F99),
                c(android.R.color.system_neutral1_100, 0xFFE6E0E9), c(android.R.color.system_neutral2_200, 0xFFCAC4D0),
                c(android.R.color.system_accent1_200, 0xFFD0BCFF), c(android.R.color.system_accent2_200, 0xFFCCC2DC), c(android.R.color.system_accent3_200, 0xFFEFB8C8), c(android.R.color.system_accent1_800, 0xFF381E72),
                0xFF81C995.toInt(), 0xFFF2B8B5.toInt(), 0xFFFFB951.toInt(), 0xFF1F1F1F.toInt(), true, true)
        } else {
            val bg = c(android.R.color.system_neutral1_10, 0xFFFEF7FF)
            Pal(bg, bg, bg, c(android.R.color.system_neutral1_50, 0xFFF3EDF7), 0, c(android.R.color.system_neutral1_100, 0xFFE6E0E9), c(android.R.color.system_neutral2_500, 0xFF79747E),
                c(android.R.color.system_neutral1_900, 0xFF1D1B20), c(android.R.color.system_neutral2_700, 0xFF49454F),
                c(android.R.color.system_accent1_600, 0xFF6750A4), c(android.R.color.system_accent2_600, 0xFF625B71), c(android.R.color.system_accent3_600, 0xFF7D5260), c(android.R.color.system_accent1_0, 0xFFFFFFFF),
                0xFF1B6E3A.toInt(), 0xFFB3261E.toInt(), 0xFF8B5000.toInt(), 0xFFFFFFFF.toInt(), false, true)
        }
    }

    @Volatile private var p: Pal = aurora()

    /** Wczytuje wybrany styl (Prefs.materialYou) i aktualny tryb jasny/ciemny; wolac przed budowaniem widokow. */
    fun load(ctx: Context) { p = if (Prefs(ctx).materialYou) material(ctx) else aurora() }

    /** Motyw okna: przy Material You na Androidzie 10+ jasny/ciemny wg systemu (wolac przed super.onCreate). */
    fun theme(act: Activity) {
        if (Prefs(act).materialYou && android.os.Build.VERSION.SDK_INT >= 29) act.setTheme(R.style.GuardMaterial)
    }

    /** Kolory paskow systemowych i ikon pod aktualny styl. */
    @Suppress("DEPRECATION")
    fun applyWindow(act: Activity) {
        load(act)
        act.window.statusBarColor = p.bg1; act.window.navigationBarColor = if (p.material) p.bg1 else p.bg2
        if (!p.dark) {
            var f = act.window.decorView.systemUiVisibility or android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (android.os.Build.VERSION.SDK_INT >= 26) f = f or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            act.window.decorView.systemUiVisibility = f
        }
    }

    val CYAN: Int get() = p.primary
    val PURPLE: Int get() = p.secondary
    val PINK: Int get() = p.tertiary
    val INK: Int get() = p.ink
    val INK2: Int get() = p.ink2
    val OK: Int get() = p.ok
    val BAD: Int get() = p.bad
    val WARN: Int get() = p.warn
    val ON_PRIMARY: Int get() = p.onPrimary
    val DARK: Boolean get() = p.dark

    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density + 0.5f).toInt()

    fun background(): GradientDrawable =
        if (p.material) GradientDrawable().apply { setColor(p.bg1) }
        else GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(p.bg1, p.bg2, p.bg3))

    private fun round(ctx: Context, fill: Int, radius: Int, stroke: Int = 0, strokeW: Int = 1): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill); cornerRadius = dp(ctx, radius).toFloat()
            if (stroke != 0) setStroke(dp(ctx, strokeW), stroke)
        }

    fun card(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
        background = round(ctx, p.cardFill, if (p.material) 24 else 20, p.cardStroke)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(ctx, 12) }
    }

    fun section(ctx: Context, text: String): TextView = TextView(ctx).apply {
        if (p.material) { this.text = text; textSize = 14f; setTextColor(p.primary); letterSpacing = 0.02f } else { this.text = text.uppercase(); textSize = 12f; setTextColor(INK2); letterSpacing = 0.14f }
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(ctx, 4), dp(ctx, 18), 0, dp(ctx, 8))
    }

    fun label(ctx: Context, text: String): TextView = TextView(ctx).apply {
        this.text = text; textSize = 12f; setTextColor(INK2); setPadding(dp(ctx, 2), dp(ctx, 12), 0, dp(ctx, 4))
    }

    fun input(ctx: Context, value: String, secret: Boolean = false, number: Boolean = false): EditText = EditText(ctx).apply {
        setText(value); setSingleLine(); setTextColor(INK); setHintTextColor(INK2); textSize = 15f
        background = round(ctx, p.inputFill, if (p.material) 14 else 12, p.inputStroke)
        setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
        if (secret) inputType = (if (number) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT) or (if (number) InputType.TYPE_NUMBER_VARIATION_PASSWORD else InputType.TYPE_TEXT_VARIATION_PASSWORD)
    }

    fun primary(ctx: Context, text: String, onClick: () -> Unit): Button = Button(ctx).apply {
        this.text = text; isAllCaps = false; textSize = 16f; typeface = Typeface.DEFAULT_BOLD; setTextColor(p.onPrimary); stateListAnimator = null
        background = if (p.material) GradientDrawable().apply { setColor(p.primary); cornerRadius = dp(ctx, 100).toFloat() } else GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(CYAN, PURPLE)).apply { cornerRadius = dp(ctx, 14).toFloat() }
        setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(ctx, 18); bottomMargin = dp(ctx, 4) }
        setOnClickListener { onClick() }
    }

    fun secondary(ctx: Context, text: String, onClick: () -> Unit): Button = Button(ctx).apply {
        this.text = text; isAllCaps = false; textSize = 14f; setTextColor(CYAN); stateListAnimator = null
        background = GradientDrawable().apply { setColor(Color.TRANSPARENT); cornerRadius = dp(ctx, if (p.material) 100 else 14).toFloat(); setStroke(dp(ctx, 1), if (p.material) p.inputStroke else CYAN) }
        setPadding(dp(ctx, 16), dp(ctx, 10), dp(ctx, 16), dp(ctx, 10))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(ctx, 8) }
        setOnClickListener { onClick() }
    }

    /** Okno PIN-u rodzica: duze pole z duza czcionka, srodkowane, wygodne dla palca. */
    fun askPin(act: android.app.Activity, pin: String, ok: () -> Unit, cancel: () -> Unit) {
        val d = dp(act, 1)
        val et = EditText(act).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD; hint = "PIN"; textSize = 34f; gravity = Gravity.CENTER
            setTextColor(INK); setHintTextColor(INK2); letterSpacing = 0.3f; maxLines = 1
            transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()   /* setSingleLine() nadpisywalo maskowanie cyfr */
            background = round(act, p.inputFill, 16, p.inputStroke)
            setPadding(24 * d, 22 * d, 24 * d, 22 * d); minWidth = 260 * d
        }
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(24 * d, 12 * d, 24 * d, 4 * d); addView(et, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)) }
        val dlg = android.app.AlertDialog.Builder(act, if (p.dark || android.os.Build.VERSION.SDK_INT < 29) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert).setTitle("PIN rodzica").setView(box).setCancelable(false)
            .setPositiveButton("OK", null).setNegativeButton("Anuluj") { _, _ -> cancel() }.create()
        dlg.setOnShowListener {
            dlg.getButton(android.app.AlertDialog.BUTTON_POSITIVE).apply { textSize = 18f; setOnClickListener { if (et.text.toString() == pin) { dlg.dismiss(); ok() } else { et.setText(""); et.error = "Zły PIN" } } }
            dlg.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).textSize = 18f
            et.requestFocus(); dlg.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        }
        dlg.show()
    }

    /** Wiersz z kropka statusu; klikniecie (opcjonalne) otwiera odpowiednie ustawienie. */
    fun statusRow(ctx: Context, title: String, detail: String, state: Boolean?, onClick: (() -> Unit)? = null): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(ctx, 8), 0, dp(ctx, 8))
        val col = when (state) { true -> OK; false -> BAD; null -> WARN }
        addView(TextView(ctx).apply {
            text = when (state) { true -> "✓"; false -> "✕"; null -> "•" }; textSize = 16f; setTextColor(p.onStatus); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(col) }
        }, LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 26)))
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(ctx, 12), 0, 0, 0)
            addView(TextView(ctx).apply { text = title; textSize = 15f; setTextColor(INK) })
            if (detail.isNotBlank()) addView(TextView(ctx).apply { text = detail; textSize = 12f; setTextColor(INK2) })
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (onClick != null) {
            addView(TextView(ctx).apply { text = "›"; textSize = 22f; setTextColor(INK2) })
            isClickable = true; setOnClickListener { onClick() }
        }
    }
}
