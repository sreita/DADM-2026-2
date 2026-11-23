package co.edu.unal.reto11

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.edu.unal.reto11.ui.theme.AccentBlue
import co.edu.unal.reto11.ui.theme.AccentGold
import co.edu.unal.reto11.ui.theme.AccentRed
import co.edu.unal.reto11.ui.theme.AccentViolet
import co.edu.unal.reto11.ui.theme.BackgroundBottom
import co.edu.unal.reto11.ui.theme.BackgroundTop
import co.edu.unal.reto11.ui.theme.SurfaceColor
import co.edu.unal.reto11.ui.theme.SurfaceHigh
import co.edu.unal.reto11.ui.theme.TextPrimary
import co.edu.unal.reto11.ui.theme.TextSecondary

@Composable
fun ChatScreen(chat: ChatViewModel, onVerEnMapa: (Lugar) -> Unit) {
    val ctx = chat.contexto ?: return
    BackHandler { chat.cerrar() }
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BackgroundTop, BackgroundBottom)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        ChatTopBar(ctx, onBack = chat::cerrar)
        if (!GeminiClient.hasKey) NoKeyCard()
        Box(Modifier.weight(1f)) {
            if (chat.mensajes.isEmpty()) {
                EmptyChat(ctx, enabled = GeminiClient.hasKey, onPick = chat::enviar)
            } else {
                Messages(chat, onVerEnMapa)
            }
        }
        AnimatedVisibility(
            chat.mensajes.isNotEmpty() && !chat.enviando && GeminiClient.hasKey,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut()
        ) {
            SuggestionRow(ctx.sugerencias, onPick = chat::enviar)
        }
        ChatInput(
            enviando = chat.enviando,
            enabled = GeminiClient.hasKey,
            onSend = chat::enviar,
            onStop = chat::detener
        )
    }
}

@Composable
private fun ChatTopBar(ctx: ChatContexto, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) { Text("←", fontSize = 22.sp, color = TextPrimary) }
        Box(
            Modifier.size(42.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(AccentViolet, AccentBlue))),
            contentAlignment = Alignment.Center
        ) { Text(ctx.emoji, fontSize = 20.sp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                ctx.titulo, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(ctx.subtitulo, color = TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            "Gemini",
            fontSize = 11.sp, color = AccentBlue, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(end = 10.dp).clip(CircleShape)
                .background(AccentBlue.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun NoKeyCard() {
    Card(
        modifier = Modifier.padding(12.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AccentGold.copy(alpha = 0.14f), contentColor = TextPrimary),
        border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("🔑 Falta la API key de Gemini", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Crea una gratis en aistudio.google.com, agrégala a local.properties como " +
                    "GEMINI_API_KEY=… y vuelve a compilar la app.",
                fontSize = 13.sp, color = TextSecondary, lineHeight = 18.sp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyChat(ctx: ChatContexto, enabled: Boolean, onPick: (String) -> Unit) {
    val pulse = rememberInfiniteTransition(label = "hello")
    val scale by pulse.animateFloat(1f, 1.08f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "s")
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(ctx.emoji, fontSize = (54 * scale).sp)
        Spacer(Modifier.height(12.dp))
        Text("¡Hola! Soy tu Guía Cultural", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            "Conozco los ${ctx.lugares.size} lugares de esta consulta. Pregúntame lo que quieras o elige una idea:",
            color = TextSecondary, fontSize = 14.sp, lineHeight = 19.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ctx.sugerencias.forEach { s -> SuggestionChip(s, enabled) { onPick(s) } }
        }
    }
}

@Composable
private fun SuggestionChip(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text,
        color = if (enabled) TextPrimary else TextSecondary,
        fontSize = 13.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    )
}

@Composable
private fun SuggestionRow(items: List<String>, onPick: (String) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = 6.dp)
    ) {
        items(items) { s -> SuggestionChip(s) { onPick(s) } }
    }
}

@Composable
private fun Messages(chat: ChatViewModel, onVerEnMapa: (Lugar) -> Unit) {
    val state = rememberLazyListState()
    val last = chat.mensajes.lastOrNull()
    // follow the answer while it is being written
    LaunchedEffect(chat.mensajes.size, last?.text?.length) {
        if (chat.mensajes.isNotEmpty()) state.animateScrollToItem(chat.mensajes.lastIndex, scrollOffset = 100_000)
    }
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(chat.mensajes, key = { it.id }) { m ->
            Box(Modifier.animateItem()) {
                if (m.role == Turno.USER) UserBubble(m.text)
                else ModelBubble(m, onRetry = chat::reintentar, onVerEnMapa = onVerEnMapa)
            }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            text,
            color = Color.White,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                .background(Brush.linearGradient(listOf(AccentViolet, Color(0xFF6E5FE8))))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelBubble(m: Mensaje, onRetry: () -> Unit, onVerEnMapa: (Lugar) -> Unit) {
    val border = if (m.error) AccentRed.copy(alpha = 0.6f) else SurfaceHigh
    val shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
    Column(
        Modifier
            .fillMaxWidth(0.94f)
            .clip(shape)
            .background(if (m.error) AccentRed.copy(alpha = 0.12f) else SurfaceColor)
            .border(1.dp, border, shape)
    ) {
        Column(
            Modifier
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .animateContentSize()
        ) {
            if (m.text.isEmpty() && m.streaming) {
                TypingDots()
            } else if (m.error) {
                Text("⚠️ ${m.text}", color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                TextButton(onClick = onRetry) { Text("⟳ Reintentar", color = AccentGold) }
            } else {
                SelectionContainer {
                    MarkdownText(
                        if (m.streaming) m.text + " ▍" else m.text,
                        color = TextPrimary, accent = AccentGold, muted = AccentBlue
                    )
                }
                if (m.cortado) TextButton(onClick = onRetry) { Text("⟳ Pedirla otra vez", color = AccentGold) }
            }
            AnimatedVisibility(m.lugares.isNotEmpty(), enter = fadeIn() + scaleIn(initialScale = 0.9f)) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    Text("Ver en el mapa:", color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        m.lugares.take(8).forEach { l ->
                            Text(
                                "${l.style.emoji} ${l.nombre.prettyName()}",
                                fontSize = 12.sp,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 220.dp)
                                    .clip(CircleShape)
                                    .background(Color(l.style.color).copy(alpha = 0.22f))
                                    .clickable { onVerEnMapa(l) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypingDots() {
    val t = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
        repeat(3) { i ->
            val a by t.animateFloat(
                0.25f, 1f,
                infiniteRepeatable(tween(500, delayMillis = i * 160), RepeatMode.Reverse),
                label = "dot$i"
            )
            Box(Modifier.size(9.dp).alpha(a).clip(CircleShape).background(AccentBlue))
        }
    }
}

@Composable
private fun ChatInput(enviando: Boolean, enabled: Boolean, onSend: (String) -> Unit, onStop: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val send = {
        if (text.isNotBlank()) {
            onSend(text)
            text = ""
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextField(
            value = text,
            onValueChange = { text = it },
            enabled = enabled,
            placeholder = { Text("Pregúntale a la guía…") },
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send, capitalization = KeyboardCapitalization.Sentences),
            keyboardActions = KeyboardActions(onSend = { if (!enviando) send() }),
            shape = RoundedCornerShape(24.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = SurfaceColor,
                unfocusedContainerColor = SurfaceColor,
                disabledContainerColor = SurfaceColor,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            ),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        AnimatedContent(
            targetState = enviando,
            transitionSpec = { (scaleIn() + fadeIn()).togetherWith(scaleOut() + fadeOut()) },
            label = "sendStop"
        ) { busy ->
            val active = busy || (enabled && text.isNotBlank())
            Box(
                Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(
                        if (busy) AccentRed
                        else if (active) AccentViolet else SurfaceHigh
                    )
                    .clickable(enabled = active) { if (busy) onStop() else send() },
                contentAlignment = Alignment.Center
            ) {
                Text(if (busy) "■" else "➤", color = Color.White, fontSize = if (busy) 16.sp else 20.sp)
            }
        }
    }
}
