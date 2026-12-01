package co.edu.unal.reto12

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class Vista { LISTA, MAPA }

class CulturaViewModel : ViewModel() {

    // ---- options for the form, also read from the web service
    var tipos by mutableStateOf<List<Faceta>>(emptyList()); private set
    var departamentos by mutableStateOf<List<Faceta>>(emptyList()); private set
    var municipios by mutableStateOf<List<Faceta>>(emptyList()); private set
    var loadingMunicipios by mutableStateOf(false); private set
    var optionsError by mutableStateOf(false); private set

    // ---- the form (parameters that will be sent)
    var form by mutableStateOf(Consulta(departamento = "Bogotá, D. C.", tipo = "Museo / Entidad Museal")); private set

    // ---- last answer of the service
    var consulta by mutableStateOf<Consulta?>(null); private set
    var lugares by mutableStateOf<List<Lugar>>(emptyList()); private set
    var total by mutableIntStateOf(0); private set
    var loading by mutableStateOf(false); private set
    var loadingMore by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var requestUrl by mutableStateOf(""); private set
    var elapsedMs by mutableStateOf(0L); private set

    var vista by mutableStateOf(Vista.LISTA)
    var selectedId by mutableStateOf<String?>(null); private set
    val selected get() = lugares.firstOrNull { it.id == selectedId }
    val canLoadMore get() = lugares.size < total && !loading

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private var searchJob: Job? = null
    private var municipiosJob: Job? = null

    init {
        loadOptions()
        buscar()
    }

    fun loadOptions() {
        optionsError = false
        viewModelScope.launch {
            try {
                val t = async { CulturaApi.tipos() }
                val d = async { CulturaApi.departamentos() }
                tipos = t.await()
                departamentos = d.await()
                if (form.departamento.isNotBlank()) loadMunicipios(form.departamento)
            } catch (e: ServiceException) {
                optionsError = true
                _messages.send("No se pudieron cargar los filtros: ${e.message}")
            }
        }
    }

    private fun loadMunicipios(depto: String) {
        municipiosJob?.cancel()
        municipios = emptyList()
        if (depto.isBlank()) return
        municipiosJob = viewModelScope.launch {
            loadingMunicipios = true
            try {
                municipios = CulturaApi.municipios(depto)
            } catch (e: ServiceException) {
                _messages.send("No se pudieron cargar los municipios: ${e.message}")
            } finally {
                loadingMunicipios = false
            }
        }
    }

    fun setNombre(value: String) { form = form.copy(nombre = value) }

    fun setTipo(value: String) { form = form.copy(tipo = value) }

    fun setDepartamento(value: String) {
        if (value == form.departamento) return
        form = form.copy(departamento = value, municipio = "")
        loadMunicipios(value)
    }

    fun setMunicipio(value: String) { form = form.copy(municipio = value) }

    fun limpiar() {
        form = Consulta()
        municipios = emptyList()
    }

    /** Sends the form to the web service (first page + total in parallel). */
    fun buscar() {
        val c = form.copy(nombre = form.nombre.trim())
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            loading = true
            error = null
            selectedId = null
            val start = System.currentTimeMillis()
            try {
                val count = async { CulturaApi.total(c) }
                val page = CulturaApi.lugares(c, 0)
                total = count.await()
                lugares = page
                consulta = c
                requestUrl = CulturaApi.lastUrl
                elapsedMs = System.currentTimeMillis() - start
            } catch (e: ServiceException) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    /** Next page (SoQL $offset). */
    fun cargarMas() {
        val c = consulta ?: return
        if (loadingMore || !canLoadMore) return
        viewModelScope.launch {
            loadingMore = true
            try {
                val more = CulturaApi.lugares(c, lugares.size)
                val known = lugares.mapTo(HashSet()) { it.id }
                lugares = lugares + more.filter { it.id !in known }
                if (more.isEmpty()) total = lugares.size
            } catch (e: ServiceException) {
                _messages.send(e.message ?: "Error al cargar más")
            } finally {
                loadingMore = false
            }
        }
    }

    fun select(id: String?) { selectedId = id }

    fun verEnMapa(id: String) {
        selectedId = id
        vista = Vista.MAPA
    }
}
