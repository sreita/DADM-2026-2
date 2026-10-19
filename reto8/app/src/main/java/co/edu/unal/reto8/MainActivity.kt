package co.edu.unal.reto8

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import co.edu.unal.reto8.ui.theme.BackgroundBottom
import co.edu.unal.reto8.ui.theme.BackgroundTop
import co.edu.unal.reto8.ui.theme.Reto8Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            Reto8Theme {
                DirectoryApp()
            }
        }
    }
}

// The three screens of the app
private const val SCREEN_LIST = 0
private const val SCREEN_DETAIL = 1
private const val SCREEN_FORM = 2

/** Where the user is: a screen plus the company it is about (0 = none / a new company). */
private data class Route(val screen: Int, val id: Long)

private val RouteSaver = listSaver<Route, Any>(
    save = { listOf(it.screen, it.id) },
    restore = { Route(it[0] as Int, it[1] as Long) }
)

private val ListRoute = Route(SCREEN_LIST, 0L)

@Composable
fun DirectoryApp() {
    // Everything that must survive a rotation is kept with rememberSaveable
    var route by rememberSaveable(stateSaver = RouteSaver) { mutableStateOf(ListRoute) }
    var query by rememberSaveable { mutableStateOf("") }
    var classificationMask by rememberSaveable { mutableIntStateOf(0) }

    // Back goes one step up: form -> detail (when editing) -> list
    BackHandler(enabled = route.screen != SCREEN_LIST) {
        route = if (route.screen == SCREEN_FORM && route.id != 0L) Route(SCREEN_DETAIL, route.id) else ListRoute
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BackgroundTop, BackgroundBottom)))
            .systemBarsPadding()
    ) {
        AnimatedContent(
            targetState = route,
            transitionSpec = {
                val forward = targetState.screen > initialState.screen
                val direction = if (forward) 1 else -1
                (fadeIn() + slideInHorizontally { it / 4 * direction })
                    .togetherWith(fadeOut() + slideOutHorizontally { -it / 4 * direction })
            },
            label = "route"
        ) { current ->
            when (current.screen) {
                SCREEN_DETAIL -> DetailScreen(
                    id = current.id,
                    onBack = { route = ListRoute },
                    onEdit = { route = Route(SCREEN_FORM, current.id) },
                    onDeleted = { route = ListRoute }
                )

                SCREEN_FORM -> FormScreen(
                    id = current.id,
                    onClose = {
                        route = if (current.id != 0L) Route(SCREEN_DETAIL, current.id) else ListRoute
                    },
                    onSaved = { savedId -> route = Route(SCREEN_DETAIL, savedId) }
                )

                else -> ListScreen(
                    query = query,
                    onQueryChange = { query = it },
                    classificationMask = classificationMask,
                    onMaskChange = { classificationMask = it },
                    onOpen = { route = Route(SCREEN_DETAIL, it) },
                    onAdd = { route = Route(SCREEN_FORM, 0L) }
                )
            }
        }
    }
}
