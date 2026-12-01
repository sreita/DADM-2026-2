package co.edu.unal.reto12

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.edu.unal.reto12.ui.theme.AccentBlue
import co.edu.unal.reto12.ui.theme.AccentGold
import co.edu.unal.reto12.ui.theme.AccentGreen
import co.edu.unal.reto12.ui.theme.AccentRed
import co.edu.unal.reto12.ui.theme.AccentViolet
import co.edu.unal.reto12.ui.theme.BackgroundBottom
import co.edu.unal.reto12.ui.theme.BackgroundTop
import co.edu.unal.reto12.ui.theme.SurfaceColor
import co.edu.unal.reto12.ui.theme.SurfaceHigh
import co.edu.unal.reto12.ui.theme.TextPrimary
import co.edu.unal.reto12.ui.theme.TextSecondary
import coil.compose.AsyncImage

/** First screen: the only way in is "Continuar con Google". */
@Composable
fun LoginScreen(auth: AuthViewModel) {
    val context = LocalContext.current
    val anim = rememberInfiniteTransition(label = "login")
    val pulse by anim.animateFloat(
        1f, 1.08f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse"
    )
    val spin by anim.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "spin")
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(BackgroundTop, BackgroundBottom))),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(visible, enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { it / 6 }) {
            Column(
                Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(28.dp).widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // logo: a spinning gradient ring around the museum
                Box(Modifier.size(132.dp).scale(pulse), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(132.dp).rotate(spin).clip(CircleShape)
                            .background(Brush.sweepGradient(listOf(AccentViolet, AccentBlue, AccentGold, AccentViolet)))
                    )
                    Box(
                        Modifier.size(118.dp).clip(CircleShape).background(BackgroundTop),
                        contentAlignment = Alignment.Center
                    ) { Text("🏛️", fontSize = 54.sp) }
                }
                Spacer(Modifier.height(26.dp))
                Text("Guía Cultural IA", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Museos, bibliotecas y patrimonio de Colombia, con una guía de inteligencia artificial ✨",
                    fontSize = 15.sp, color = TextSecondary, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(36.dp))

                GoogleButton(cargando = auth.cargando) { auth.loginConGoogle(context) }

                Spacer(Modifier.height(22.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SurfaceColor.copy(alpha = 0.7f))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔒", fontSize = 20.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "El inicio de sesión lo hace Google. Tu contraseña se escribe en la pantalla de Google: " +
                            "esta app nunca la ve ni la guarda.",
                        fontSize = 13.sp, color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun GoogleButton(cargando: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(29.dp)).background(Color.White)
            .clickable(enabled = !cargando, onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (cargando) {
            CircularProgressIndicator(Modifier.size(24.dp), color = Color(0xFF4285F4), strokeWidth = 3.dp)
            Spacer(Modifier.width(14.dp))
            Text("Esperando a Google…", color = Color(0xFF3C4043), fontSize = 17.sp, fontWeight = FontWeight.Medium)
        } else {
            Text(googleG(), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(14.dp))
            Text("Continuar con Google", color = Color(0xFF3C4043), fontSize = 17.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** A "G" in the four Google colors (text only, no logo file). */
private fun googleG() = buildAnnotatedString {
    withStyle(SpanStyle(brush = Brush.sweepGradient(listOf(Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853), Color(0xFF4285F4), Color(0xFFEA4335))))) {
        append("G")
    }
}

/** The message the PDF asks for: success or failure of the sign-in. */
@Composable
fun ResultadoLoginOverlay(resultado: ResultadoLogin?, onContinuar: () -> Unit, onReintentar: () -> Unit) {
    AnimatedVisibility(resultado != null, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            contentAlignment = Alignment.Center
        ) {
            // keeps the last value while the card animates out
            var ultimo by remember { mutableStateOf(resultado) }
            if (resultado != null) ultimo = resultado
            var shown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { shown = true }
            AnimatedVisibility(shown, enter = scaleIn(initialScale = 0.7f) + fadeIn(), exit = scaleOut() + fadeOut()) {
                when (val r = ultimo) {
                    is ResultadoLogin.Exito -> ResultadoCard(
                        color = AccentGreen,
                        icono = { Avatar(r.usuario, 84) },
                        titulo = "¡Autenticación exitosa!",
                        texto = "Hola, ${r.usuario.primerNombre} 👋\nIniciaste sesión con Google como ${r.usuario.email}",
                        boton = "Entrar a la guía",
                        onClick = onContinuar
                    )
                    is ResultadoLogin.Fallo -> ResultadoCard(
                        color = AccentRed,
                        icono = { Text("❌", fontSize = 60.sp) },
                        titulo = "Autenticación fallida",
                        texto = r.motivo,
                        boton = "Intentar de nuevo",
                        onClick = onReintentar,
                        secundario = "Cerrar" to onContinuar
                    )
                    null -> {}
                }
            }
        }
    }
}

@Composable
private fun ResultadoCard(
    color: Color,
    icono: @Composable () -> Unit,
    titulo: String,
    texto: String,
    boton: String,
    onClick: () -> Unit,
    secundario: Pair<String, () -> Unit>? = null
) {
    Column(
        Modifier.padding(28.dp).widthIn(max = 400.dp).clip(RoundedCornerShape(28.dp)).background(SurfaceColor)
            .border(2.dp, color.copy(alpha = 0.6f), RoundedCornerShape(28.dp)).padding(26.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(104.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            icono()
        }
        Spacer(Modifier.height(18.dp))
        Text(titulo, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = color, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(texto, fontSize = 15.sp, color = TextSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp))
                .background(Brush.horizontalGradient(listOf(AccentViolet, AccentBlue))).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Text(boton, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        if (secundario != null) {
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = secundario.second),
                contentAlignment = Alignment.Center
            ) { Text(secundario.first, color = TextSecondary, fontSize = 15.sp) }
        }
    }
}

/** Google photo of the user, or their initial when there is none. */
@Composable
fun Avatar(usuario: Usuario, sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(Brush.linearGradient(listOf(AccentViolet, AccentBlue))),
        contentAlignment = Alignment.Center
    ) {
        Text(usuario.primerNombre.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (sizeDp * 0.42f).sp)
        if (usuario.foto != null) {
            AsyncImage(
                model = usuario.foto, contentDescription = usuario.nombre,
                contentScale = ContentScale.Crop, modifier = Modifier.size(sizeDp.dp).clip(CircleShape)
            )
        }
    }
}

/** Avatar in the header; tapping it shows who is signed in and "Cerrar sesión". */
@Composable
fun CuentaButton(usuario: Usuario, onCerrarSesion: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(Modifier.clip(CircleShape).border(2.dp, AccentViolet, CircleShape).padding(2.dp).clickable { open = true }) {
            Avatar(usuario, 38)
        }
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = SurfaceHigh, shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp).widthIn(min = 220.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(usuario, 44)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(usuario.nombre.ifBlank { usuario.primerNombre }, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(usuario.email, color = TextSecondary, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Sesión iniciada con Google ✅", color = AccentGreen, fontSize = 12.sp)
            }
            HorizontalDivider(color = TextSecondary.copy(alpha = 0.2f))
            Row(
                Modifier.fillMaxWidth().clickable { open = false; onCerrarSesion() }.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🚪", fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Text("Cerrar sesión", color = AccentRed, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
