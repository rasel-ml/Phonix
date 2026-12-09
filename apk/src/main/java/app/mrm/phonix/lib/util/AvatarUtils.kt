package app.mrm.phonix.lib.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat

/**
 * A round avatar for someone without a photo: a filled circle with the person's initials, or with
 * an icon when there are no initials (unknown number, company, conference).
 *
 * It is drawn into a bitmap with explicit colours, so it looks the same everywhere (list rows, the
 * call screen, notifications) and never depends on which theme a drawable happened to be loaded in.
 *
 * @param background colour of the circle
 * @param foreground colour of the initials or icon
 */
fun createPlaceholderAvatar(
    context: Context,
    sizePx: Int,
    @ColorInt background: Int,
    @ColorInt foreground: Int,
    @DrawableRes iconRes: Int,
    initials: String? = null
): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val center = sizePx / 2f

    canvas.drawCircle(center, center, center, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = background })

    val text = initials?.trim()?.take(2)?.uppercase()
    if (!text.isNullOrEmpty()) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = foreground
            textSize = sizePx * 0.4f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val baseline = center - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(text, center, baseline, paint)
    } else {
        ContextCompat.getDrawable(context, iconRes)?.mutate()?.let { icon ->
            DrawableCompat.setTint(DrawableCompat.wrap(icon), foreground)
            val inset = (sizePx * 0.25f).toInt()
            icon.setBounds(inset, inset, sizePx - inset, sizePx - inset)
            icon.draw(canvas)
        }
    }
    return bitmap
}
