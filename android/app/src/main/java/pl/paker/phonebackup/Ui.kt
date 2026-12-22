package pl.paker.phonebackup

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.widget.Button
import android.widget.CompoundButton

/** Wspolny wyglad rodziny Paker (te same kolory i ksztalty co Menedzer Paker na Androida). */
object Ui {
    var dark = false; private set
    var BG = 0; private set
    var CARD = 0; private set
    var INK = 0; private set
    var MUTED = 0; private set
    var LINE = 0; private set
    var OFF = 0; private set
    var OFF_TEXT = 0; private set
    var FIELD = 0; private set
    val ACCENT = 0xFFE8751A.toInt()

    init { apply(false) }

    /** Kolory standardu Paker: jasne albo granatowe tło, białe lub ciemne karty, pomarańczowy przycisk główny. */
    fun apply(night: Boolean) {
        dark = night
        fun c(light: Long, dark: Long) = (if (night) dark else light).toInt()
        BG = c(0xFFF3F5F9, 0xFF0D1526); CARD = c(0xFFFFFFFF, 0xFF13203A); INK = c(0xFF1A2233, 0xFFE7ECF6); MUTED = c(0xFF5D6B82, 0xFF9AA7C0)
        LINE = c(0xFFD5DAE3, 0xFF2A3550); OFF = c(0xFFE1E5EC, 0xFF222D45); OFF_TEXT = c(0xFF6B7588, 0xFF8290AB); FIELD = c(0xFFF3F5F9, 0xFF1A2742)
    }

    fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    fun round(ctx: Context, fill: Int, radiusDp: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(ctx, radiusDp).toFloat()
        if (stroke != null) setStroke(dp(ctx, 1), stroke)
    }

    /** Przycisk: glowny (pomaranczowy) albo dodatkowy (bialy z ramka); wylaczony jest szary. */
    fun styleButton(ctx: Context, b: Button, primary: Boolean) {
        b.isAllCaps = false
        b.textSize = 14f
        b.stateListAnimator = null
        b.minHeight = 0; b.minimumHeight = dp(ctx, 44)
        b.minWidth = 0; b.minimumWidth = 0
        b.setPadding(dp(ctx, 12), 0, dp(ctx, 12), 0)
        val bg = StateListDrawable()
        bg.addState(intArrayOf(-android.R.attr.state_enabled), round(ctx, OFF, 10))
        bg.addState(intArrayOf(), if (primary) round(ctx, ACCENT, 10) else round(ctx, FIELD, 10, LINE))
        b.background = bg
        b.setTextColor(
            ColorStateList(
                arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
                intArrayOf(OFF_TEXT, if (primary) 0xFFFFFFFF.toInt() else INK)
            )
        )
    }

    /** Pola wyboru i przelaczniki w kolorze rodziny Paker. */
    fun tint(c: CompoundButton) {
        c.buttonTintList = ColorStateList(
            arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(OFF_TEXT, ACCENT, MUTED)
        )
        c.setTextColor(
            ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()), intArrayOf(OFF_TEXT, INK))
        )
    }
}
