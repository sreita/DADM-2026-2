package co.edu.unal.reto9

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** A short notice for the snackbar; [retry] adds a "Reintentar" button. */
data class UiMessage(val text: String, val retry: Boolean = false)

/** Where the search circle comes from. */
enum class CenterSource { GPS, ADDRESS, MAP, DEFAULT }

/**
 * Holds the state of the map screen (it survives rotations): the search center,
 * the places found around it and the user's preferences.
 */
class NearbyViewModel(app: Application) : AndroidViewModel(app) {

    private val settings = SettingsStore(app)

    var radiusKm by mutableFloatStateOf(settings.radiusKm)
        private set
    var categories by mutableStateOf(settings.categories)
        private set

    var center by mutableStateOf<GeoPos?>(null)
        private set
    var centerSource by mutableStateOf(CenterSource.DEFAULT)
        private set
    var centerLabel by mutableStateOf("")
        private set
    var myLocation by mutableStateOf<GeoPos?>(null)
        private set

    var places by mutableStateOf(emptyList<Place>())
        private set
    var selectedId by mutableStateOf<String?>(null)
        private set

    var loading by mutableStateOf(false)
        private set
    var locating by mutableStateOf(false)
        private set
    var geocoding by mutableStateOf(false)
        private set

    /** Bumped whenever the map should re-frame the search circle. */
    var cameraVersion by mutableIntStateOf(0)
        private set

    private val messageChannel = Channel<UiMessage>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    private var searchJob: Job? = null
    private var labelJob: Job? = null
    private var locationSignal: CancellationSignal? = null

    // Places already downloaded for the current center and radius, per category,
    // so turning a category off and on again does not hit the network
    private val cache = HashMap<PlaceCategory, List<Place>>()

    val selected: Place? get() = places.firstOrNull { it.id == selectedId }

    fun hasLocationPermission(): Boolean {
        val app = getApplication<Application>()
        return listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
            ContextCompat.checkSelfPermission(app, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    /** Called once the permission dialog was answered (or was not needed). */
    fun onPermissionResult(granted: Boolean) {
        if (granted) locate()
        else {
            message("Sin permiso de ubicación. Busca una dirección o mantén presionado el mapa.")
            if (center == null) useFallback()
        }
    }

    /** Asks the GPS (or the network provider) for the current position and searches around it. */
    @SuppressLint("MissingPermission")
    fun locate() {
        if (!hasLocationPermission()) {
            onPermissionResult(false)
            return
        }
        val app = getApplication<Application>()
        val manager = app.getSystemService(LocationManager::class.java)
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        if (providers.isEmpty()) {
            message("Activa la ubicación del teléfono para usar el GPS")
            if (center == null) useFallback()
            return
        }

        // A recent cached fix makes the first answer instant; a fresh one refines it
        val cached = providers.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
        if (cached != null) useGps(cached, forceRecenter = true)

        locationSignal?.cancel()
        val signal = CancellationSignal().also { locationSignal = it }
        locating = true
        LocationManagerCompat.getCurrentLocation(
            manager, providers.first(), signal, ContextCompat.getMainExecutor(app)
        ) { location ->
            locating = false
            when {
                location != null -> useGps(location, forceRecenter = cached == null)
                cached == null -> {
                    message("No pudimos obtener tu ubicación. Intenta de nuevo al aire libre.")
                    if (center == null) useFallback()
                }
            }
        }
    }

    private fun useGps(location: Location, forceRecenter: Boolean) {
        val pos = GeoPos(location.latitude, location.longitude)
        myLocation = pos
        // A fresh fix that barely moved does not need a new search
        val current = center
        val moved = current == null || GeoMath.distance(current, pos) > 50
        if (forceRecenter || (centerSource == CenterSource.GPS && moved)) {
            setCenter(pos, CenterSource.GPS)
        }
    }

    private fun useFallback() {
        setCenter(UNAL_BOGOTA, CenterSource.DEFAULT, "Universidad Nacional de Colombia, Bogotá")
    }

    /** Moves the search circle and looks for places around the new center. */
    fun setCenter(pos: GeoPos, source: CenterSource, label: String? = null) {
        center = pos
        centerSource = source
        cache.clear()
        selectedId = null
        cameraVersion++
        labelJob?.cancel()
        if (label != null) {
            centerLabel = label
        } else {
            centerLabel = ""
            labelJob = viewModelScope.launch {
                centerLabel = runCatching { OsmApi.reverse(pos) }.getOrNull()
                    ?: String.format(java.util.Locale.US, "%.5f, %.5f", pos.lat, pos.lon)
            }
        }
        refresh()
    }

    fun searchAddress(query: String) {
        val text = query.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            geocoding = true
            try {
                val result = OsmApi.geocode(text)
                if (result == null) message("No encontramos «$text». Prueba con más detalles (ciudad, barrio).")
                else setCenter(result.first, CenterSource.ADDRESS, result.second)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message("No se pudo buscar la dirección. Revisa tu conexión.")
            } finally {
                geocoding = false
            }
        }
    }

    fun refresh() {
        val pos = center ?: return
        searchJob?.cancel()
        val chosen = categories
        val missing = chosen.filter { it !in cache }.toSet()
        showCached(chosen)
        if (missing.isEmpty()) {
            loading = false
            return
        }
        val radiusM = (radiusKm * 1000).roundToInt()
        searchJob = viewModelScope.launch {
            val thisJob = coroutineContext.job
            loading = true
            try {
                val found = OsmApi.nearbyPlaces(pos, radiusM, missing).groupBy { it.category }
                missing.forEach { cache[it] = found[it].orEmpty() }
                showCached(categories)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message("Los servidores de OpenStreetMap están ocupados. Intenta de nuevo.", retry = true)
            } finally {
                if (searchJob == thisJob) loading = false
            }
        }
    }

    /** Shows what is already downloaded for these categories, nearest first. */
    private fun showCached(chosen: Set<PlaceCategory>) {
        places = chosen.flatMap { cache[it].orEmpty() }.sortedBy { it.distanceM }.take(Overpass.MAX_PLACES)
        if (places.none { it.id == selectedId }) selectedId = null
    }

    fun updateRadius(km: Float) {
        val value = SettingsStore.clampRadius(km)
        if (value == radiusKm) return
        radiusKm = value
        settings.radiusKm = value
        cache.clear()
        cameraVersion++
        refresh()
    }

    fun toggleCategory(category: PlaceCategory) {
        categories = if (category in categories) categories - category else categories + category
        settings.categories = categories
        refresh()
    }

    fun select(id: String?) {
        selectedId = id
    }

    private fun message(text: String, retry: Boolean = false) {
        messageChannel.trySend(UiMessage(text, retry))
    }

    override fun onCleared() {
        locationSignal?.cancel()
    }

    companion object {
        val UNAL_BOGOTA = GeoPos(4.638193, -74.084046)
    }
}
