package co.edu.unal.reto10

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

/** OpenStreetMap (osmdroid) with one pin per result of the web service. */
@Composable
fun OsmMap(
    lugares: List<Lugar>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    val pins = remember { PinFactory(context) }
    val labels = remember { LabelsOverlay(context) }
    val events = remember {
        MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                currentOnSelect(null)
                return false
            }

            override fun longPressHelper(p: GeoPoint) = false
        })
    }
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 4.0
            maxZoomLevel = 19.5
            overlayManager.tilesOverlay.loadingBackgroundColor = 0xFFF5F3EF.toInt()
            overlayManager.tilesOverlay.loadingLineColor = 0xFFE0DDD6.toInt()
            controller.setZoom(5.5)
            controller.setCenter(GeoPoint(4.6, -74.1))
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)

    LaunchedEffect(lugares, selectedId) {
        labels.lugares = lugares
        labels.selectedId = selectedId
        val overlays = mapView.overlays
        overlays.clear()
        overlays += events
        lugares.filter { it.hasCoords }.sortedBy { it.id == selectedId }.forEach { lugar ->
            overlays += Marker(mapView).apply {
                position = lugar.toGeoPoint()
                icon = pins.pin(lugar.style, lugar.id == selectedId)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = lugar.nombre
                infoWindow = null
                setOnMarkerClickListener { _, _ ->
                    currentOnSelect(lugar.id)
                    true
                }
            }
        }
        overlays += labels
        mapView.invalidate()
    }

    // Frame all the results when they change (unless a place is selected)
    LaunchedEffect(lugares) {
        if (selectedId != null) return@LaunchedEffect
        val points = lugares.filter { it.hasCoords }.map { it.toGeoPoint() }
        if (points.isEmpty()) return@LaunchedEffect
        val zoomTo = {
            if (points.size == 1) {
                mapView.controller.setZoom(LabelsOverlay.FOCUS_ZOOM)
                mapView.controller.setCenter(points[0])
            } else {
                val box = BoundingBox.fromGeoPoints(points)
                val padLat = maxOf(box.latitudeSpan * 0.15, 0.002)
                val padLon = maxOf(box.longitudeSpanWithDateLine * 0.15, 0.002)
                mapView.zoomToBoundingBox(
                    BoundingBox(box.latNorth + padLat, box.lonEast + padLon, box.latSouth - padLat * 2.5, box.lonWest - padLon),
                    false, 0
                )
            }
        }
        if (mapView.width > 0 && mapView.height > 0) zoomTo()
        else mapView.addOnFirstLayoutListener { _, _, _, _, _ -> zoomTo() }
    }

    // Glide to the selected place
    LaunchedEffect(selectedId) {
        val lugar = lugares.firstOrNull { it.id == selectedId && it.hasCoords } ?: return@LaunchedEffect
        // keep the pin in the upper part, above the detail card
        fun target(zoom: Double): GeoPoint {
            val span = mapView.boundingBox.latitudeSpan / Math.pow(2.0, zoom - mapView.zoomLevelDouble)
            return GeoPoint(lugar.lat!! - span * 0.25, lugar.lon!!)
        }
        val zoom = maxOf(mapView.zoomLevelDouble, LabelsOverlay.FOCUS_ZOOM)
        if (mapView.width > 0) {
            mapView.controller.animateTo(target(zoom), zoom, 600L)
        } else mapView.addOnFirstLayoutListener { _, _, _, _, _ ->
            mapView.controller.setZoom(LabelsOverlay.FOCUS_ZOOM)
            mapView.controller.setCenter(lugar.toGeoPoint())
            mapView.controller.setCenter(target(LabelsOverlay.FOCUS_ZOOM))
        }
    }
}
