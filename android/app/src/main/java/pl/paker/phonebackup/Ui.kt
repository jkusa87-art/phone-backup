package pl.paker.phonebackup

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.widget.Button
import android.widget.CompoundButton

/** Wspolny wyglad rodziny Paker (te same kolory i ksztalty co Menedzer Paker na Androida). */
object Ui {
    const val BG = 0xFFF6F1E7.toInt()
    const val CARD = 0xFFFFFFFF.toInt()
    const val INK = 0xFF2B2B30.toInt()
    const val MUTED = 0xFF6B6B73.toInt()
    const val ACCENT = 0xFFE8751A.toInt()
    const val LINE = 0xFFE3DCCD.toInt()
    const val OFF = 0xFFD6D2CC.toInt()
    const val OFF_TEXT = 0xFF5D5D63.toInt()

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
        bg.addState(intArrayOf(), if (primary) round(ctx, ACCENT, 10) else round(ctx, CARD, 10, LINE))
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
            intArrayOf(0xFFBDB6A8.toInt(), ACCENT, MUTED)
        )
        c.setTextColor(
            ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()), intArrayOf(0xFF9A9A9F.toInt(), INK))
        )
    }
}
