package co.edu.unal.reto11

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.edu.unal.reto11.ui.theme.AccentBlue
import co.edu.unal.reto11.ui.theme.AccentGold
import co.edu.unal.reto11.ui.theme.AccentViolet
import co.edu.unal.reto11.ui.theme.BackgroundTop
import co.edu.unal.reto11.ui.theme.SurfaceColor
import co.edu.unal.reto11.ui.theme.SurfaceHigh
import co.edu.unal.reto11.ui.theme.TextPrimary
import co.edu.unal.reto11.ui.theme.TextSecondary

/** A moving violet-blue gradient used for everything "IA". */
@Composable
fun aiBrush(): Brush {
    val t = rememberInfiniteTransition(label = "aiBrush")
    val shift by t.animateFloat(0f, 600f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "shift")
    return Brush.linearGradient(
        listOf(AccentViolet, AccentBlue, Color(0xFFE48BFF), AccentViolet),
        start = Offset(shift, 0f),
        end = Offset(shift + 600f, 200f),
        tileMode = TileMode.Mirror
    )
}

/** Floating buttons over the results: chat about the search + plan generator. */
@Composable
fun AiButtons(visible: Boolean, onPlan: () -> Unit, onChat: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible,
        enter = scaleIn(initialScale = 0.6f) + fadeIn(),
        exit = scaleOut(targetScale = 0.6f) + fadeOut(),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .size(50.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(SurfaceHigh)
                    .clickable(onClick = onChat),
                contentAlignment = Alignment.Center
            ) { Text("💬", fontSize = 21.sp) }
            Row(
                Modifier
                    .shadow(10.dp, RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .background(aiBrush())
                    .clickable(onClick = onPlan)
                    .padding(horizontal = 20.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("✨", fontSize = 18.sp)
                Spacer(Modifier.width(8.dp))
                Text("Plan con IA", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun AskAiButton(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(aiBrush())
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("✨  Pregúntale a la Guía IA", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/** The form that builds the plan prompt from the user's choices. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlanSheet(consulta: Consulta, total: Int, onDismiss: () -> Unit, onCrear: (PlanOpciones) -> Unit) {
    var duracion by rememberSaveable { mutableStateOf(PlanOpciones.DURACIONES[1]) }
    var compania by rememberSaveable { mutableStateOf(PlanOpciones.COMPANIAS[0]) }
    var intereses by rememberSaveable { mutableStateOf(listOf<String>()) }
    var extra by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceColor
    ) {
        Column(
            Modifier.padding(horizontal = 22.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState())
        ) {
            Text("✨ Plan cultural con IA", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = TextPrimary)
            Text(
                "Gemini armará un itinerario con los ${minOf(total, Prompts.MAX_LUGARES)} primeros lugares de tu " +
                    "búsqueda (${Prompts.consultaTexto(consulta)}).",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
            )
            Section("⏱️ ¿Cuánto tiempo tienes?")
            Chips(PlanOpciones.DURACIONES, selected = { it == duracion }) { duracion = it }
            Section("👥 ¿Con quién vas?")
            Chips(PlanOpciones.COMPANIAS, selected = { it == compania }) { compania = it }
            Section("💜 ¿Qué te interesa? (opcional)")
            Chips(PlanOpciones.INTERESES, selected = { it in intereses }) {
                intereses = if (it in intereses) intereses - it else intereses + it
            }
            Section("📝 Algo más (opcional)")
            OutlinedTextField(
                value = extra,
                onValueChange = { if (it.length <= 200) extra = it },
                placeholder = { Text("Ej: no tengo carro, presupuesto bajo…") },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentViolet,
                    unfocusedBorderColor = SurfaceHigh,
                    unfocusedContainerColor = BackgroundTop.copy(alpha = 0.4f),
                    focusedContainerColor = BackgroundTop.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(aiBrush())
                    .clickable { onCrear(PlanOpciones(duracion, compania, intereses.toSet(), extra)) },
                contentAlignment = Alignment.Center
            ) {
                Text("✨ Crear mi plan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            if (!GeminiClient.hasKey) {
                Spacer(Modifier.height(8.dp))
                Text("⚠️ Falta la API key de Gemini en local.properties", color = AccentGold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(16.dp))
    Text(title, fontWeight = FontWeight.SemiBold, color = TextPrimary, fontSize = 15.sp)
    Spacer(Modifier.height(8.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(options: List<String>, selected: (String) -> Boolean, onClick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            val on = selected(o)
            FilterChip(
                selected = on,
                onClick = { onClick(o) },
                label = { Text(o) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = BackgroundTop.copy(alpha = 0.4f),
                    labelColor = TextSecondary,
                    selectedContainerColor = AccentViolet.copy(alpha = 0.3f),
                    selectedLabelColor = TextPrimary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = on,
                    borderColor = SurfaceHigh, selectedBorderColor = AccentViolet, selectedBorderWidth = 1.5.dp
                )
            )
        }
    }
}
