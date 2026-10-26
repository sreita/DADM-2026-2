package co.edu.unal.reto9

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.text.TextPaint
import androidx.core.graphics.createBitmap
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import kotlin.math.hypot

fun GeoPos.toGeoPoint() = GeoPoint(lat, lon)

/** Draws the round pins used as map markers. */
class PinFactory(private val context: Context) {
    private val density = context.resources.displayMetrics.density
    private val cache = HashMap<String, BitmapDrawable>()

    fun category(category: PlaceCategory, selected: Boolean): BitmapDrawable =
        cache.getOrPut("${category.name}-$selected") {
            pin(category.emoji, category.color.toInt(), if (selected) 46f else 34f)
        }

    fun searchCenter(): BitmapDrawable = cache.getOrPut("center") { pin("🎯", 0xFF8B7CFF.toInt(), 38f) }

    /** Blue "you are here" dot with a soft halo. */
    fun me(): BitmapDrawable = cache.getOrPut("me") {
        val size = (34 * density).toInt()
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        val c = size / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = 0x554FC3F7
        canvas.drawCircle(c, c, c, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(c, c, 9 * density, paint)
        paint.color = 0xFF2196F3.toInt()
        canvas.drawCircle(c, c, 6.5f * density, paint)
        BitmapDrawable(context.resources, bitmap)
    }

    private fun pin(emoji: String, color: Int, sizeDp: Float): BitmapDrawable {
        val size = (sizeDp * density).toInt()
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        val c = size / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // shadow, white ring, colored disc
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

/** The translucent circle that shows the search radius around the center. */
class SearchAreaOverlay(context: Context) : Overlay() {
    var center: GeoPos? = null
    var radiusM: Double = 1000.0

    private val density = context.resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x268B7CFF }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xCC8B7CFF.toInt()
        strokeWidth = 2 * density
        pathEffect = DashPathEffect(floatArrayOf(10 * density, 6 * density), 0f)
    }
    private val p1 = Point()
    private val p2 = Point()

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val c = center ?: return
        val point = c.toGeoPoint()
        val projection = mapView.projection
        projection.toPixels(point, p1)
        projection.toPixels(point.destinationPoint(radiusM, 90.0), p2)
        val r = hypot((p2.x - p1.x).toFloat(), (p2.y - p1.y).toFloat())
        canvas.drawCircle(p1.x.toFloat(), p1.y.toFloat(), r, fill)
        canvas.drawCircle(p1.x.toFloat(), p1.y.toFloat(), r, stroke)
    }
}

/**
 * Writes the name of every place under its pin. When labels would overlap, the
 * nearest place wins; the selected one is always shown, even when zoomed out.
 */
class LabelsOverlay(context: Context) : Overlay() {
    var places: List<Place> = emptyList()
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
        val ordered = places.sortedBy { if (it.id == selectedId) -1.0 else it.distanceM }
        val maxWidth = 150 * density
        val padX = 6 * density
        val padY = 3 * density
        drawn.clear()
        for (place in ordered) {
            val selected = place.id == selectedId
            if (!showAll && !selected) continue
            mapView.projection.toPixels(place.pos.toGeoPoint(), point)
            val text = TextUtils.ellipsize(place.name, textPaint, maxWidth, TextUtils.TruncateAt.END).toString()
            val width = textPaint.measureText(text)
            val pinRadius = (if (selected) 23 else 17) * density
            val top = point.y + pinRadius + 2 * density
            val rect = RectF(
                point.x - width / 2 - padX, top,
                point.x + width / 2 + padX, top + textPaint.textSize + 2 * padY
            )
            if (!selected && drawn.any { RectF.intersects(it, rect) }) continue
            drawn += rect
            val radius = rect.height() / 2
            canvas.drawRoundRect(rect, radius, radius, background)
            border.color = place.category.color.toInt()
            canvas.drawRoundRect(rect, radius, radius, border)
            canvas.drawText(text, rect.left + padX, rect.top + padY - textPaint.ascent(), textPaint)
        }
    }

    companion object {
        const val LABEL_ZOOM = 13.5

        /** Zoom used when the map glides to a selected place. */
        const val FOCUS_ZOOM = 16.0
    }
}
