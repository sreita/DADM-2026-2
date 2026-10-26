package co.edu.unal.reto9

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import co.edu.unal.reto9.ui.theme.AccentBlue
import co.edu.unal.reto9.ui.theme.AccentViolet
import co.edu.unal.reto9.ui.theme.BackgroundBottom
import co.edu.unal.reto9.ui.theme.SurfaceColor
import co.edu.unal.reto9.ui.theme.SurfaceHigh
import co.edu.unal.reto9.ui.theme.TextPrimary
import co.edu.unal.reto9.ui.theme.TextSecondary
import kotlin.math.roundToInt

private val PanelColor = SurfaceColor.copy(alpha = 0.96f)

@Composable
fun NearbyScreen(vm: NearbyViewModel = viewModel()) {
    val snackbar = remember { SnackbarHostState() }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> if (result.isNotEmpty()) vm.onPermissionResult(result.values.any { it }) }
    val locationPermissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION
    )
    val locateMe = {
        if (vm.hasLocationPermission()) vm.locate() else permissionLauncher.launch(locationPermissions)
    }

    // First start: ask for the location (a rotation keeps the current center)
    LaunchedEffect(Unit) {
        if (vm.center == null) locateMe()
    }
    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            val result = snackbar.showSnackbar(
                msg.text,
                actionLabel = if (msg.retry) "Reintentar" else null,
                duration = if (msg.retry) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) vm.refresh()
        }
    }
    BackHandler(enabled = vm.selectedId != null) { vm.select(null) }

    Box(Modifier.fillMaxSize().background(BackgroundBottom)) {
        OsmMap(
            center = vm.center,
            centerSource = vm.centerSource,
            myLocation = vm.myLocation,
            radiusKm = vm.radiusKm,
            places = vm.places,
            selectedId = vm.selectedId,
            cameraVersion = vm.cameraVersion,
            onSelect = vm::select,
            onLongPress = { vm.setCenter(it, CenterSource.MAP) },
            modifier = Modifier.fillMaxSize()
        )

        TopPanel(
            vm = vm,
            onOpenSettings = { showSettings = true },
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
        )

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding(),
            horizontalAlignment = Alignment.End
        ) {
            SnackbarHost(snackbar, Modifier.fillMaxWidth())
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    "© OpenStreetMap",
                    color = TextSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(BackgroundBottom.copy(alpha = 0.75f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Spacer(Modifier.weight(1f))
                LocateButton(locating = vm.locating, onClick = locateMe)
            }
            Spacer(Modifier.height(10.dp))
            BottomPanel(vm, onOpenSettings = { showSettings = true })
        }
    }

    if (showSettings) {
        SettingsSheet(
            radiusKm = vm.radiusKm,
            onRadiusChange = vm::updateRadius,
            onDismiss = { showSettings = false }
        )
    }
}

// ---------------------------------------------------------------- top

@Composable
private fun TopPanel(vm: NearbyViewModel, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val search = {
        focus.clearFocus()
        vm.searchAddress(query)
    }

    Column(modifier.fillMaxWidth().padding(top = 8.dp)) {
        Card(
            modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = PanelColor, contentColor = TextPrimary),
            elevation = CardDefaults.cardElevation(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar una dirección o lugar…") },
                    leadingIcon = { Text("🔎", fontSize = 18.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.weight(1f)
                )
                AnimatedContent(vm.geocoding, label = "geocoding") { busy ->
                    if (busy) {
                        CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.5.dp)
                    } else if (query.isNotBlank()) {
                        IconButton(onClick = search) { Text("➜", fontSize = 20.sp, color = AccentViolet) }
                    } else {
                        Spacer(Modifier.width(0.dp))
                    }
                }
                IconButton(onClick = onOpenSettings) { Text("⚙️", fontSize = 20.sp) }
            }
        }

        CenterLabel(vm.centerSource, vm.centerLabel, vm.center != null)

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(PlaceCategory.entries) { category ->
                val selected = category in vm.categories
                val tint = Color(category.color)
                FilterChip(
                    selected = selected,
                    onClick = { vm.toggleCategory(category) },
                    label = { Text("${category.emoji}  ${category.label}") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = PanelColor,
                        labelColor = TextSecondary,
                        selectedContainerColor = tint.copy(alpha = 0.28f),
                        selectedLabelColor = TextPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = SurfaceHigh,
                        selectedBorderColor = tint,
                        selectedBorderWidth = 1.5.dp
                    )
                )
            }
        }

        AnimatedVisibility(
            vm.loading,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            LinearProgressIndicator(
                Modifier.padding(horizontal = 24.dp, vertical = 4.dp).fillMaxWidth().clip(CircleShape),
                color = AccentBlue,
                trackColor = SurfaceHigh
            )
        }
    }
}

@Composable
private fun CenterLabel(source: CenterSource, label: String, visible: Boolean) {
    AnimatedVisibility(visible, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        val (emoji, title) = when (source) {
            CenterSource.GPS -> "📍" to "Tu ubicación"
            CenterSource.ADDRESS -> "🎯" to "Dirección buscada"
            CenterSource.MAP -> "🎯" to "Punto del mapa"
            CenterSource.DEFAULT -> "🏛️" to "Ubicación por defecto"
        }
        Row(
            Modifier
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(PanelColor)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .animateContentSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(emoji, fontSize = 14.sp)
            Spacer(Modifier.width(6.dp))
            Text(title, color = AccentBlue, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(
                if (label.isBlank()) " · buscando dirección…" else " · $label",
                color = TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LocateButton(locating: Boolean, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "locate")
    val angle by transition.animateFloat(
        0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "angle"
    )
    val pulse by transition.animateFloat(
        1f, 1.12f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulse"
    )
    FloatingActionButton(
        onClick = onClick,
        containerColor = AccentViolet,
        contentColor = Color.White,
        shape = CircleShape,
        modifier = Modifier.scale(if (locating) pulse else 1f)
    ) {
        Text(if (locating) "🛰️" else "📍", fontSize = 22.sp, modifier = Modifier.rotate(if (locating) angle else 0f))
    }
}

// ---------------------------------------------------------------- bottom

@Composable
private fun BottomPanel(vm: NearbyViewModel, onOpenSettings: () -> Unit) {
    AnimatedContent(
        targetState = vm.selected,
        transitionSpec = {
            (slideInVertically { it / 2 } + fadeIn()).togetherWith(slideOutVertically { it / 2 } + fadeOut())
        },
        contentKey = { it?.id },
        label = "bottom"
    ) { place ->
        if (place != null) PlaceDetail(place, onClose = { vm.select(null) })
        else PlacesStrip(vm, onOpenSettings)
    }
}

@Composable
private fun PlacesStrip(vm: NearbyViewModel, onOpenSettings: () -> Unit) {
    val radius = GeoMath.formatKm(vm.radiusKm)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        colors = CardDefaults.cardColors(containerColor = PanelColor, contentColor = TextPrimary)
    ) {
        Column(Modifier.padding(vertical = 14.dp).animateContentSize()) {
            Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                val title = when {
                    vm.categories.isEmpty() -> "Elige al menos una categoría"
                    vm.loading && vm.places.isEmpty() -> "Buscando lugares a $radius…"
                    vm.places.isEmpty() -> "Nada cerca a $radius"
                    vm.places.size == 1 -> "1 lugar a menos de $radius"
                    else -> "${vm.places.size} lugares a menos de $radius"
                }
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text(
                    "Radio $radius ✎",
                    color = AccentViolet,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            if (vm.places.isEmpty()) {
                Text(
                    when {
                        vm.categories.isEmpty() -> "Toca las categorías de arriba para ver hospitales, sitios turísticos y más."
                        vm.loading -> "Consultando OpenStreetMap…"
                        else -> "Prueba con un radio más grande, otras categorías o mantén presionado el mapa para buscar en otro punto."
                    },
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                )
            } else {
                Spacer(Modifier.height(10.dp))
                val listState = rememberLazyListState()
                LaunchedEffect(vm.places) { listState.scrollToItem(0) }
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(vm.places, key = { it.id }) { place ->
                        PlaceCard(place, onClick = { vm.select(place.id) }, modifier = Modifier.animateItem())
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBadge(category: PlaceCategory, size: Int) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Color(category.color).copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center
    ) {
        Text(category.emoji, fontSize = (size * 0.48f).sp)
    }
}

@Composable
private fun PlaceCard(place: Place, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier.width(190.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceHigh),
        border = BorderStroke(1.dp, Color(place.category.color).copy(alpha = 0.45f))
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(place.category, 40)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    place.name,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 17.sp
                )
                Text(
                    "${GeoMath.formatDistance(place.distanceM)} · ${place.category.label}",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PlaceDetail(place: Place, onClose: () -> Unit) {
    val context = LocalContext.current
    fun open(uri: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri.toUri()))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No hay una aplicación para abrir esto", Toast.LENGTH_SHORT).show()
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        colors = CardDefaults.cardColors(containerColor = PanelColor, contentColor = TextPrimary)
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(place.category, 52)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(place.name, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 23.sp)
                    Text(
                        "${place.category.label} · a ${GeoMath.formatDistance(place.distanceM)}",
                        color = Color(place.category.color),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onClose) { Text("✕", fontSize = 18.sp, color = TextSecondary) }
            }
            val details = listOfNotNull(
                place.address.takeIf { it.isNotBlank() }?.let { "🏠" to it },
                place.openingHours.takeIf { it.isNotBlank() }?.let { "🕒" to it },
                place.phone.takeIf { it.isNotBlank() }?.let { "📞" to it }
            )
            if (details.isNotEmpty()) Spacer(Modifier.height(10.dp))
            details.forEach { (emoji, text) ->
                Row(Modifier.padding(vertical = 2.dp)) {
                    Text(emoji, fontSize = 13.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(text, color = TextSecondary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    val label = Uri.encode(place.name)
                    open("geo:${place.pos.lat},${place.pos.lon}?q=${place.pos.lat},${place.pos.lon}($label)")
                }) { Text("🧭  Cómo llegar") }
                if (place.phone.isNotBlank()) {
                    OutlinedButton(onClick = { open("tel:${place.phone.filter { it.isDigit() || it == '+' }}") }) {
                        Text("📞")
                    }
                }
                if (place.website.isNotBlank()) {
                    OutlinedButton(onClick = {
                        open(if (place.website.startsWith("http")) place.website else "https://${place.website}")
                    }) { Text("🌐") }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(radiusKm: Float, onRadiusChange: (Float) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var value by remember { mutableFloatStateOf(radiusKm) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SurfaceColor) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text("Preferencias", fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Radio de búsqueda", color = TextSecondary, modifier = Modifier.weight(1f))
                AnimatedContent(GeoMath.formatKm(value), label = "radius") { text ->
                    Text(text, color = AccentViolet, fontWeight = FontWeight.Bold, fontSize = 26.sp)
                }
            }
            Slider(
                value = value,
                onValueChange = { value = (it * 2).roundToInt() / 2f },
                valueRange = SettingsStore.MIN_RADIUS_KM..SettingsStore.MAX_RADIUS_KM,
                steps = ((SettingsStore.MAX_RADIUS_KM - SettingsStore.MIN_RADIUS_KM) * 2).toInt() - 1,
                onValueChangeFinished = { onRadiusChange(value) }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.5f, 1f, 2f, 5f, 10f).forEach { preset ->
                    FilterChip(
                        selected = value == preset,
                        onClick = {
                            value = preset
                            onRadiusChange(preset)
                        },
                        label = { Text(GeoMath.formatKm(preset)) },
                        modifier = Modifier.widthIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Se guarda en las preferencias del teléfono, igual que las categorías elegidas. " +
                    "Consejo: mantén presionado el mapa para buscar alrededor de otro punto.",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}
