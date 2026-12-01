package co.edu.unal.reto12

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import co.edu.unal.reto12.ui.theme.AccentBlue
import co.edu.unal.reto12.ui.theme.AccentGold
import co.edu.unal.reto12.ui.theme.AccentRed
import co.edu.unal.reto12.ui.theme.AccentViolet
import co.edu.unal.reto12.ui.theme.BackgroundBottom
import co.edu.unal.reto12.ui.theme.BackgroundTop
import co.edu.unal.reto12.ui.theme.SurfaceColor
import co.edu.unal.reto12.ui.theme.SurfaceHigh
import co.edu.unal.reto12.ui.theme.TextPrimary
import co.edu.unal.reto12.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

private val numberFormat: NumberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-CO"))
private fun Int.fmt(): String = numberFormat.format(this)

@Composable
fun CulturaScreen(
    vm: CulturaViewModel = viewModel(),
    chat: ChatViewModel = viewModel(),
    cuenta: @Composable () -> Unit = {}
) {
    val snackbar = remember { SnackbarHostState() }
    var planOpen by rememberSaveable { mutableStateOf(false) }
    val askLugar: (Lugar) -> Unit = { lugar ->
        chat.abrir(Prompts.lugar(lugar, vm.lugares))
        // the list's detail sheet is a dialog: close it so it does not cover the chat
        if (vm.vista == Vista.LISTA) vm.select(null)
    }
    var filtersOpen by rememberSaveable { mutableStateOf(true) }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    // the map needs the room: fold the form when switching to it (portrait)
    LaunchedEffect(vm.vista) { if (vm.vista == Vista.MAPA && !landscape) filtersOpen = false }
    BackHandler(enabled = vm.selectedId != null || vm.vista == Vista.MAPA) {
        if (vm.selectedId != null) vm.select(null) else vm.vista = Vista.LISTA
    }

    val buscar = {
        vm.buscar()
        if (!landscape) filtersOpen = false
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BackgroundTop, BackgroundBottom)))
            .statusBarsPadding()
    ) {
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .width(360.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                ) {
                    Header(cuenta)
                    FiltersCard(vm, onSearch = buscar)
                }
                ResultsPanel(vm, askLugar, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Header(cuenta)
                AnimatedContent(
                    targetState = filtersOpen,
                    transitionSpec = { fadeIn(tween(250)).togetherWith(fadeOut(tween(150))) },
                    label = "filters"
                ) { open ->
                    if (open) FiltersCard(vm, onSearch = buscar, onCollapse = { filtersOpen = false })
                    else FiltersSummary(vm, onEdit = { filtersOpen = true })
                }
                ResultsPanel(vm, askLugar, Modifier.weight(1f))
            }
        }
        AiButtons(
            visible = vm.consulta != null && vm.lugares.isNotEmpty() && vm.selectedId == null && !vm.loading,
            onPlan = { planOpen = true },
            onChat = { vm.consulta?.let { chat.abrir(Prompts.busqueda(it, vm.lugares, vm.total)) } },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp)
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    if (planOpen) {
        val c = vm.consulta ?: Consulta()
        PlanSheet(
            consulta = c,
            total = vm.total,
            onDismiss = { planOpen = false },
            onCrear = { opciones ->
                planOpen = false
                chat.abrir(Prompts.plan(c, vm.lugares, vm.total), Prompts.planPedido(opciones, c))
            }
        )
    }

    // Detail sheet for the list view (the map view shows its own card)
    val selected = vm.selected
    if (selected != null && vm.vista == Vista.LISTA) {
        DetailSheet(
            selected,
            onDismiss = { vm.select(null) },
            onVerEnMapa = { vm.verEnMapa(selected.id) },
            onAsk = { askLugar(selected) }
        )
    }
}

// ---------------------------------------------------------------- header + form

@Composable
private fun Header(cuenta: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(AccentViolet, AccentBlue))),
            contentAlignment = Alignment.Center
        ) { Text("🏛️", fontSize = 22.sp) }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("Guía Cultural IA", fontWeight = FontWeight.Bold, fontSize = 21.sp, color = TextPrimary)
            Text("datos.gov.co + Gemini ✨", fontSize = 12.sp, color = TextSecondary)
        }
        Spacer(Modifier.weight(1f))
        cuenta()
    }
}

@Composable
private fun FiltersCard(vm: CulturaViewModel, onSearch: () -> Unit, onCollapse: (() -> Unit)? = null) {
    val focus = LocalFocusManager.current
    val form = vm.form
    val send = {
        focus.clearFocus()
        onSearch()
    }
    Card(
        modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceColor, contentColor = TextPrimary)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Parámetros de la consulta", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (onCollapse != null && vm.consulta != null) {
                    Text(
                        "Ocultar ▴", color = AccentViolet, fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onCollapse)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            OutlinedTextField(
                value = form.nombre,
                onValueChange = vm::setNombre,
                label = { Text("Nombre del lugar (opcional)") },
                placeholder = { Text("Ej: biblioteca, teatro, oro…") },
                leadingIcon = { Text("🔎", fontSize = 16.sp) },
                trailingIcon = if (form.nombre.isNotEmpty()) {
                    { IconButton(onClick = { vm.setNombre("") }) { Text("✕", color = TextSecondary) } }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { send() }),
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Picker(
                    label = "Departamento",
                    value = form.departamento,
                    options = vm.departamentos,
                    allLabel = "Todo el país",
                    loading = vm.departamentos.isEmpty() && !vm.optionsError,
                    onPick = vm::setDepartamento,
                    modifier = Modifier.weight(1f)
                )
                Picker(
                    label = "Municipio",
                    value = form.municipio,
                    options = vm.municipios,
                    allLabel = if (form.departamento.isBlank()) "Elige depto." else "Todos",
                    loading = vm.loadingMunicipios,
                    enabled = form.departamento.isNotBlank(),
                    onPick = vm::setMunicipio,
                    modifier = Modifier.weight(1f)
                )
            }
            Text("Tipo de lugar", fontSize = 12.sp, color = TextSecondary)
            TipoChips(vm.tipos, form.tipo, vm::setTipo)
            if (vm.optionsError) {
                TextButton(onClick = vm::loadOptions) { Text("⟳ Reintentar cargar filtros", color = AccentGold) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = vm::limpiar, enabled = !form.isEmpty) { Text("Limpiar") }
                Button(
                    onClick = send,
                    enabled = !vm.loading,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
                ) {
                    AnimatedContent(vm.loading, label = "sendBtn") { busy ->
                        if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp)
                        else Text("Consultar servicio  ➜", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AccentViolet,
    unfocusedBorderColor = SurfaceHigh,
    focusedLabelColor = AccentViolet,
    unfocusedContainerColor = BackgroundTop.copy(alpha = 0.4f),
    focusedContainerColor = BackgroundTop.copy(alpha = 0.4f)
)

/** A drop-down to pick one value read from the service (with its count). */
@Composable
private fun Picker(
    label: String,
    value: String,
    options: List<Faceta>,
    allLabel: String,
    loading: Boolean,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var open by remember { mutableStateOf(false) }
    val border by animateColorAsState(if (open) AccentViolet else SurfaceHigh, label = "pickerBorder")
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(BackgroundTop.copy(alpha = 0.4f))
                .border(1.dp, border, RoundedCornerShape(16.dp))
                .clickable(enabled = enabled && options.isNotEmpty()) { open = true }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(label, fontSize = 11.sp, color = if (open) AccentViolet else TextSecondary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    value.ifBlank { allLabel },
                    color = if (enabled) TextPrimary else TextSecondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (loading) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                else Text("▾", color = TextSecondary)
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.heightIn(max = 380.dp),
            containerColor = SurfaceHigh
        ) {
            DropdownMenuItem(
                text = { Text(allLabel, fontWeight = FontWeight.SemiBold) },
                onClick = { onPick(""); open = false }
            )
            HorizontalDivider(color = SurfaceColor)
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(option.valor, modifier = Modifier.weight(1f, fill = false))
                            Spacer(Modifier.width(10.dp))
                            Text(option.total.fmt(), color = TextSecondary, fontSize = 12.sp)
                        }
                    },
                    onClick = { onPick(option.valor); open = false },
                    trailingIcon = if (option.valor == value) {
                        { Text("✓", color = AccentViolet) }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun TipoChips(tipos: List<Faceta>, selected: String, onPick: (String) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(tipos.isNotEmpty()) {
        val index = tipos.indexOfFirst { it.valor == selected }
        if (index > 0) state.scrollToItem(index)
    }
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            TipoChip("✨", "Todos", null, AccentViolet, selected.isBlank()) { onPick("") }
        }
        if (tipos.isEmpty()) {
            item {
                Text("Cargando tipos…", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(10.dp))
            }
        }
        items(tipos, key = { it.valor }) { tipo ->
            val style = TipoStyle.of(tipo.valor)
            val label = if (style.emoji == "📍") tipo.valor else style.corto
            TipoChip(style.emoji, label, tipo.total, Color(style.color), tipo.valor == selected) { onPick(tipo.valor) }
        }
    }
}

@Composable
private fun TipoChip(emoji: String, label: String, count: Int?, tint: Color, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(buildString {
                append("$emoji  $label")
                if (count != null) append("  ·  ${count.fmt()}")
            })
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = BackgroundTop.copy(alpha = 0.4f),
            labelColor = TextSecondary,
            selectedContainerColor = tint.copy(alpha = 0.28f),
            selectedLabelColor = TextPrimary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true, selected = selected,
            borderColor = SurfaceHigh, selectedBorderColor = tint, selectedBorderWidth = 1.5.dp
        )
    )
}

/** Compact line with the parameters of the last query (portrait, after searching). */
@Composable
private fun FiltersSummary(vm: CulturaViewModel, onEdit: () -> Unit) {
    val c = vm.consulta ?: vm.form
    val parts = buildList {
        if (c.tipo.isNotBlank()) add(TipoStyle.of(c.tipo).let { "${it.emoji} ${if (it.emoji == "📍") c.tipo else it.corto}" })
        add("📍 " + listOf(c.municipio, c.departamento).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Toda Colombia" })
        if (c.nombre.isNotBlank()) add("🔎 \"${c.nombre}\"")
    }
    Card(
        onClick = onEdit,
        modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceColor, contentColor = TextPrimary)
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                parts.joinToString("   "),
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text("✎ Filtros", color = AccentViolet, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
    }
}

// ---------------------------------------------------------------- results

@Composable
private fun ResultsPanel(vm: CulturaViewModel, onAsk: (Lugar) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = 10.dp)) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val shown by animateIntAsState(vm.total, tween(700), label = "total")
                Text(
                    when {
                        vm.consulta == null && vm.loading -> "Consultando…"
                        vm.consulta == null -> "Sin resultados aún"
                        vm.total == 1 -> "1 lugar"
                        else -> "${shown.fmt()} lugares"
                    },
                    fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextPrimary
                )
                if (vm.consulta != null) {
                    Text(
                        "Mostrando ${vm.lugares.size.fmt()} · respuesta en ${"%.1f".format(vm.elapsedMs / 1000f)} s",
                        fontSize = 12.sp, color = TextSecondary
                    )
                }
            }
            VistaToggle(vm.vista) { vm.vista = it }
        }
        RequestInfo(vm.requestUrl)
        AnimatedVisibility(vm.loading, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            LinearProgressIndicator(
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(CircleShape),
                color = AccentBlue, trackColor = SurfaceHigh
            )
        }
        vm.error?.let { ErrorCard(it, onRetry = vm::buscar) }

        AnimatedContent(
            targetState = vm.vista,
            transitionSpec = {
                val dir = if (targetState == Vista.MAPA) 1 else -1
                (slideInVertically { it / 6 * dir } + fadeIn()).togetherWith(fadeOut(tween(120)))
            },
            label = "vista",
            modifier = Modifier.weight(1f)
        ) { vista ->
            when (vista) {
                Vista.LISTA -> ResultsList(vm)
                Vista.MAPA -> ResultsMap(vm, onAsk)
            }
        }
    }
}

@Composable
private fun VistaToggle(vista: Vista, onChange: (Vista) -> Unit) {
    BoxWithConstraints(
        Modifier.width(150.dp).height(38.dp).clip(CircleShape).background(SurfaceColor)
    ) {
        val half = maxWidth / 2
        val offset by animateDpAsState(
            if (vista == Vista.LISTA) 0.dp else half,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            label = "toggle"
        )
        Box(
            Modifier.offset(x = offset).width(half).fillMaxHeight().padding(3.dp)
                .clip(CircleShape).background(AccentViolet)
        )
        Row(Modifier.fillMaxSize()) {
            listOf(Vista.LISTA to "☰ Lista", Vista.MAPA to "🗺️ Mapa").forEach { (v, label) ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable { onChange(v) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = if (v == vista) Color.White else TextSecondary
                    )
                }
            }
        }
    }
}

/** Shows the exact request sent to the web service (it is what the reto is about). */
@Composable
private fun RequestInfo(url: String) {
    if (url.isBlank()) return
    var open by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceColor.copy(alpha = 0.6f))
            .clickable { open = !open }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .animateContentSize()
    ) {
        Text(
            if (open) "▾ Petición GET enviada al servicio web" else "▸ Ver petición al servicio web",
            fontSize = 12.sp, color = AccentBlue, fontWeight = FontWeight.SemiBold
        )
        if (open) {
            Spacer(Modifier.height(6.dp))
            SelectionContainer {
                Text(Uri.decode(url), fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = TextSecondary, lineHeight = 15.sp)
            }
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AccentRed.copy(alpha = 0.16f), contentColor = TextPrimary),
        border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("⚠️", fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
            Text(message, fontSize = 13.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onRetry) { Text("Reintentar", color = AccentGold) }
        }
    }
}

@Composable
private fun ResultsList(vm: CulturaViewModel) {
    val state = rememberLazyListState()
    LaunchedEffect(vm.consulta) { state.scrollToItem(0) }
    if (vm.consulta != null && vm.lugares.isEmpty() && !vm.loading) {
        EmptyState()
        return
    }
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().navigationBarsPadding()
    ) {
        items(vm.lugares, key = { it.id }) { lugar ->
            LugarCard(lugar, onClick = { vm.select(lugar.id) }, modifier = Modifier.animateItem())
        }
        if (vm.canLoadMore) {
            item(key = "more") {
                // reaching the end loads the next page by itself ($offset)
                LaunchedEffect(vm.lugares.size) { vm.cargarMas() }
                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                    if (vm.loadingMore) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp)
                    else TextButton(onClick = vm::cargarMas) { Text("Cargar más") }
                }
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("🔍", fontSize = 48.sp)
        Spacer(Modifier.height(10.dp))
        Text("Ningún lugar coincide", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextPrimary)
        Text(
            "Prueba con otro tipo de lugar, otro municipio o quita el nombre.",
            color = TextSecondary, fontSize = 13.sp
        )
    }
}

@Composable
private fun TipoBadge(style: TipoStyle, size: Int) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Color(style.color).copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center
    ) { Text(style.emoji, fontSize = (size * 0.48f).sp) }
}

@Composable
private fun LugarCard(lugar: Lugar, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val style = lugar.style
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceColor, contentColor = TextPrimary),
        border = BorderStroke(1.dp, Color(style.color).copy(alpha = 0.35f))
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TipoBadge(style, 44)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    lugar.nombre.prettyName(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 18.sp
                )
                Text(
                    lugar.tipo.ifBlank { "Sin tipo" }, color = Color(style.color), fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOf(lugar.municipio, lugar.departamento).filter { it.isNotBlank() }.joinToString(", "),
                    color = TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (!lugar.hasCoords) Text("📵", fontSize = 12.sp, color = TextSecondary)
        }
    }
}

@Composable
private fun ResultsMap(vm: CulturaViewModel, onAsk: (Lugar) -> Unit) {
    val withCoords = vm.lugares.count { it.hasCoords }
    Box(
        Modifier.fillMaxSize().padding(horizontal = 12.dp).padding(top = 4.dp)
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
    ) {
        OsmMap(vm.lugares, vm.selectedId, onSelect = vm::select, modifier = Modifier.fillMaxSize())
        Text(
            "${withCoords.fmt()} en el mapa" + if (vm.canLoadMore) " · faltan ${(vm.total - vm.lugares.size).fmt()}" else "",
            fontSize = 12.sp, color = TextPrimary,
            modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                .clip(RoundedCornerShape(10.dp)).background(BackgroundBottom.copy(alpha = 0.85f))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
        if (vm.canLoadMore) {
            FilledTonalButton(
                onClick = vm::cargarMas,
                enabled = !vm.loadingMore,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
            ) { Text(if (vm.loadingMore) "Cargando…" else "+ Cargar más", fontSize = 12.sp) }
        }
        Text(
            "© OpenStreetMap", color = Color(0xFF555555), fontSize = 10.sp,
            modifier = Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(6.dp)
        )
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()) {
            AnimatedContent(
                targetState = vm.selected,
                transitionSpec = {
                    (slideInVertically { it / 2 } + fadeIn() + scaleIn(initialScale = 0.96f))
                        .togetherWith(slideOutVertically { it / 2 } + fadeOut())
                },
                contentKey = { it?.id },
                label = "mapDetail"
            ) { lugar ->
                if (lugar != null) {
                    Card(
                        modifier = Modifier.padding(10.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceColor.copy(alpha = 0.97f), contentColor = TextPrimary),
                        elevation = CardDefaults.cardElevation(8.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            LugarDetail(lugar, compact = true, onClose = { vm.select(null) }, onVerEnMapa = null, onAsk = { onAsk(lugar) })
                        }
                    }
                } else {
                    Spacer(Modifier.height(0.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- detail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailSheet(lugar: Lugar, onDismiss: () -> Unit, onVerEnMapa: () -> Unit, onAsk: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceColor
    ) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
            LugarDetail(lugar, compact = false, onClose = null, onVerEnMapa = onVerEnMapa, onAsk = onAsk)
        }
    }
}

@Composable
private fun ColumnScope.LugarDetail(
    lugar: Lugar,
    compact: Boolean,
    onClose: (() -> Unit)?,
    onVerEnMapa: (() -> Unit)?,
    onAsk: () -> Unit
) {
    val context = LocalContext.current
    val style = lugar.style
    fun open(uri: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri.toUri()))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No hay una aplicación para abrir esto", Toast.LENGTH_SHORT).show()
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        TipoBadge(style, if (compact) 46 else 56)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                lugar.nombre.prettyName(), fontWeight = FontWeight.Bold,
                fontSize = if (compact) 17.sp else 20.sp, lineHeight = if (compact) 21.sp else 24.sp,
                maxLines = if (compact) 2 else 4, overflow = TextOverflow.Ellipsis
            )
            Text(lugar.tipo, color = Color(style.color), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (onClose != null) IconButton(onClick = onClose) { Text("✕", fontSize = 18.sp, color = TextSecondary) }
    }
    Spacer(Modifier.height(12.dp))
    val rows = buildList {
        add("📍" to listOf(lugar.municipio, lugar.departamento).filter { it.isNotBlank() }.joinToString(", "))
        if (lugar.direccion.isNotBlank()) add("🏠" to lugar.direccion)
        if (!compact) {
            if (lugar.descripcion.isNotBlank()) add("📝" to lugar.descripcion)
            if (lugar.fuente.isNotBlank()) add("🗂️" to "Fuente: ${lugar.fuente}")
            if (lugar.divipola.isNotBlank()) add("🔢" to "Código DIVIPOLA: ${lugar.divipola}")
            if (lugar.hasCoords) add("🌐" to "%.5f, %.5f".format(Locale.US, lugar.lat, lugar.lon))
            else add("📵" to "Este registro no tiene coordenadas")
        }
    }
    rows.forEach { (emoji, text) ->
        Row(Modifier.padding(vertical = 3.dp)) {
            Text(emoji, fontSize = 14.sp)
            Spacer(Modifier.width(10.dp))
            Text(
                text, color = TextSecondary, fontSize = 14.sp, lineHeight = 19.sp,
                maxLines = if (compact) 1 else 6, overflow = TextOverflow.Ellipsis
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    AskAiButton(onAsk)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onVerEnMapa != null && lugar.hasCoords) {
            Button(
                onClick = onVerEnMapa,
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
            ) { Text("🗺️ Ver en mapa") }
        }
        if (lugar.hasCoords) {
            FilledTonalButton(onClick = {
                val label = Uri.encode(lugar.nombre)
                open("geo:${lugar.lat},${lugar.lon}?q=${lugar.lat},${lugar.lon}($label)")
            }) { Text("🧭 Cómo llegar") }
        }
        OutlinedButton(onClick = {
            val q = Uri.encode("${lugar.nombre} ${lugar.municipio}")
            open("https://www.google.com/search?q=$q")
        }) { Text("🌐") }
    }
}

/** Most names come in CAPITALS; show them in title case but keep short words lower. */
fun String.prettyName(): String {
    val letters = filter { it.isLetter() }
    if (letters.isEmpty() || letters.any { it.isLowerCase() }) return this
    val small = setOf("de", "del", "la", "las", "el", "los", "y", "e", "en", "a", "al", "o", "u", "para", "por", "con")
    return lowercase(Locale.forLanguageTag("es")).split(" ").mapIndexed { i, word ->
        when {
            word.isEmpty() -> word
            i > 0 && word in small -> word
            else -> word.replaceFirstChar { it.titlecase(Locale.forLanguageTag("es")) }
        }
    }.joinToString(" ")
}
