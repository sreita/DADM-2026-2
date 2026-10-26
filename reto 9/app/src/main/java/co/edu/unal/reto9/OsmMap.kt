package co.edu.unal.reto9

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

/**
 * The OpenStreetMap view (osmdroid) wrapped for Compose. It draws the search circle,
 * one pin per place with its name, and reports taps back to the screen.
 */
@Composable
fun OsmMap(
    center: GeoPos?,
    centerSource: CenterSource,
    myLocation: GeoPos?,
    radiusKm: Float,
    places: List<Place>,
    selectedId: String?,
    cameraVersion: Int,
    onSelect: (String?) -> Unit,
    onLongPress: (GeoPos) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    val pins = remember { PinFactory(context) }
    val area = remember { SearchAreaOverlay(context) }
    val labels = remember { LabelsOverlay(context) }
    val events = remember {
        MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                currentOnSelect(null)
                return false
            }

            override fun longPressHelper(p: GeoPoint): Boolean {
                currentOnLongPress(GeoPos(p.latitude, p.longitude))
                return true
            }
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
            controller.setZoom(15.0)
            controller.setCenter(NearbyViewModel.UNAL_BOGOTA.toGeoPoint())
        }
    }

    // osmdroid must follow the activity lifecycle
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
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)

    // Rebuild the overlays whenever the data changes
    LaunchedEffect(places, selectedId, center, centerSource, myLocation, radiusKm) {
        area.center = center
        area.radiusM = radiusKm * 1000.0
        labels.places = places
        labels.selectedId = selectedId

        val overlays = mapView.overlays
        overlays.clear()
        overlays += events
        overlays += area
        // the selected pin goes last so it is drawn on top
        places.sortedBy { it.id == selectedId }.forEach { place ->
            val selected = place.id == selectedId
            overlays += Marker(mapView).apply {
                position = place.pos.toGeoPoint()
                icon = pins.category(place.category, selected)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = place.name
                infoWindow = null
                setOnMarkerClickListener { _, _ ->
                    currentOnSelect(place.id)
                    true
                }
            }
        }
        if (center != null && centerSource != CenterSource.GPS) {
            overlays += Marker(mapView).apply {
                position = center.toGeoPoint()
                icon = pins.searchCenter()
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                infoWindow = null
                setOnMarkerClickListener { _, _ -> true }
            }
        }
        myLocation?.let { me ->
            overlays += Marker(mapView).apply {
                position = me.toGeoPoint()
                icon = pins.me()
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                infoWindow = null
                setOnMarkerClickListener { _, _ -> true }
            }
        }
        overlays += labels
        mapView.invalidate()
    }

    // Frame the whole search circle (a bit higher, the bottom panel covers the lower part)
    LaunchedEffect(cameraVersion) {
        val c = center ?: return@LaunchedEffect
        val radiusM = radiusKm * 1000.0
        val point = c.toGeoPoint()
        val box = BoundingBox(
            point.destinationPoint(radiusM * 1.3, 0.0).latitude,
            point.destinationPoint(radiusM * 1.1, 90.0).longitude,
            point.destinationPoint(radiusM * 1.9, 180.0).latitude,
            point.destinationPoint(radiusM * 1.1, 270.0).longitude
        )
        if (mapView.width > 0 && mapView.height > 0) {
            mapView.zoomToBoundingBox(box, true, 0)
        } else {
            mapView.addOnFirstLayoutListener { _, _, _, _, _ -> mapView.zoomToBoundingBox(box, false, 0) }
        }
    }

    // Glide to the place the user picked
    LaunchedEffect(selectedId) {
        val place = places.firstOrNull { it.id == selectedId } ?: return@LaunchedEffect
        val zoom = maxOf(mapView.zoomLevelDouble, LabelsOverlay.FOCUS_ZOOM)
        // Keep the pin in the upper part of the screen, above the detail card
        val span = mapView.boundingBox.latitudeSpan / Math.pow(2.0, zoom - mapView.zoomLevelDouble)
        val target = GeoPoint(place.pos.lat - span * 0.18, place.pos.lon)
        mapView.controller.animateTo(target, zoom, 600L)
    }
}
