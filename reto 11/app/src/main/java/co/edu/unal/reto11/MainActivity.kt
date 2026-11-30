package co.edu.unal.reto11

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import co.edu.unal.reto11.ui.theme.Reto11Theme
import org.osmdroid.config.Configuration
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GeminiClient.init(this)

        // osmdroid: identify the app to the OSM tile servers and keep the tile cache in app storage
        Configuration.getInstance().apply {
            load(applicationContext, getSharedPreferences("osmdroid", MODE_PRIVATE))
            userAgentValue = packageName
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(osmdroidBasePath, "tiles")
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            Reto11Theme {
                AppRoot()
            }
        }
    }
}

/** The search screen, with the AI chat sliding over it. */
@androidx.compose.runtime.Composable
fun AppRoot() {
    val vm: CulturaViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val chat: ChatViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    androidx.compose.foundation.layout.Box {
        CulturaScreen(vm, chat)
        androidx.compose.animation.AnimatedVisibility(
            visible = chat.abierto,
            enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut()
        ) {
            ChatScreen(chat, onVerEnMapa = { lugar ->
                chat.cerrar()
                vm.verEnMapa(lugar.id)
            })
        }
    }
}
