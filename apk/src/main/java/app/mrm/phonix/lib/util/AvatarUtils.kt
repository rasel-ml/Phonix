package app.mrm.phonix.lib.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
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


/**
 * A round version of a photo: the centre square of it, scaled to [sizePx], with transparent corners.
 * Notifications show the caller's photo as is, so it has to be cut round beforehand.
 */
fun Bitmap.toCircle(sizePx: Int): Bitmap {
    val side = minOf(width, height)
    val source = Rect((width - side) / 2, (height - side) / 2, (width + side) / 2, (height + side) / 2)
    val target = Rect(0, 0, sizePx, sizePx)

    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    canvas.drawBitmap(this, source, target, paint)
    return output
}


/**
 * The small SIM card icon of the call log, with the slot [number] in its middle, drawn into a
 * bitmap ([widthPx] x [heightPx]) so it can sit inside a line of text.
 */
fun createSimIcon(
    context: Context,
    widthPx: Int,
    heightPx: Int,
    @ColorInt tint: Int,
    number: Int?
): Bitmap {
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    ContextCompat.getDrawable(context, app.mrm.phonix.R.drawable.sim_card)?.mutate()?.let {
        val icon = DrawableCompat.wrap(it)
        DrawableCompat.setTint(icon, tint)
        icon.setBounds(0, 0, widthPx, heightPx)
        icon.draw(canvas)
    }
    if (number != null) {
        val digitColor = if (androidx.core.graphics.ColorUtils.calculateLuminance(tint) > 0.5)
            android.graphics.Color.BLACK else android.graphics.Color.WHITE
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = digitColor
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            textSize = heightPx * 0.5f
        }
        // the card's cut corner is at the top, so the digit sits a little lower than the middle
        val y = heightPx * 0.65f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(number.toString(), widthPx / 2f, y, paint)
    }
    return bitmap
}
