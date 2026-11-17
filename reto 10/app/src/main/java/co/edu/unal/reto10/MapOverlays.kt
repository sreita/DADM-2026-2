package co.edu.unal.reto10

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import androidx.core.graphics.createBitmap
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay

fun Lugar.toGeoPoint() = GeoPoint(lat ?: 0.0, lon ?: 0.0)

/** Draws the round emoji pins used as map markers. */
class PinFactory(private val context: Context) {
    private val density = context.resources.displayMetrics.density
    private val cache = HashMap<String, BitmapDrawable>()

    fun pin(style: TipoStyle, selected: Boolean): BitmapDrawable =
        cache.getOrPut("${style.emoji}-$selected") {
            draw(style.emoji, style.color.toInt(), if (selected) 46f else 32f)
        }

    private fun draw(emoji: String, color: Int, sizeDp: Float): BitmapDrawable {
        val size = (sizeDp * density).toInt()
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        val c = size / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = 0x55000000
        canvas.drawCircle(c, c + density, c - density, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(c, c, c - 2 * density, paint)
        paint.color = color
        canvas.drawCircle(c, c, c - 4.5f * density, paint)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size * 0.46f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(emoji, c, c - (text.descent() + text.ascent()) / 2, text)
        return BitmapDrawable(context.resources, bitmap)
    }
}

/**
 * Writes the name of each place under its pin when zoomed in. Overlapping labels are
 * skipped; the selected one is always shown.
 */
class LabelsOverlay(context: Context) : Overlay() {
    var lugares: List<Lugar> = emptyList()
    var selectedId: String? = null

    private val density = context.resources.displayMetrics.density
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF1F2FF.toInt()
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f, context.resources.displayMetrics)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE61D1B45.toInt() }
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    private val point = Point()
    private val drawn = ArrayList<RectF>()

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val showAll = mapView.zoomLevelDouble >= LABEL_ZOOM
        val ordered = lugares.filter { it.hasCoords }.sortedBy { it.id != selectedId }
        val maxWidth = 150 * density
        val padX = 6 * density
        val padY = 3 * density
        drawn.clear()
        for (lugar in ordered) {
            val selected = lugar.id == selectedId
            if (!showAll && !selected) continue
            mapView.projection.toPixels(lugar.toGeoPoint(), point)
            val text = TextUtils.ellipsize(lugar.nombre.prettyName(),textPaint, maxWidth, TextUtils.TruncateAt.END).toString()
            val width = textPaint.measureText(text)
            val pinRadius = (if (selected) 23 else 16) * density
            val top = point.y + pinRadius + 2 * density
            val rect = RectF(
                point.x - width / 2 - padX, top,
                point.x + width / 2 + padX, top + textPaint.textSize + 2 * padY
            )
            if (!selected && drawn.any { RectF.intersects(it, rect) }) continue
            drawn += rect
            val radius = rect.height() / 2
            canvas.drawRoundRect(rect, radius, radius, background)
            border.color = lugar.style.color.toInt()
            canvas.drawRoundRect(rect, radius, radius, border)
            canvas.drawText(text, rect.left + padX, rect.top + padY - textPaint.ascent(), textPaint)
        }
    }

    companion object {
        const val LABEL_ZOOM = 14.0
        const val FOCUS_ZOOM = 16.5
    }
}
