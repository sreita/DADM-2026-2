package co.edu.unal.reto12

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** What the app knows about the signed-in person (never a password). */
data class Usuario(val nombre: String, val email: String, val foto: String?) {
    val primerNombre: String get() = primerNombre(nombre, email)

    companion object {
        fun primerNombre(nombre: String, email: String): String =
            nombre.trim().split(Regex("\\s+")).firstOrNull { it.isNotBlank() }
                ?: email.substringBefore('@').ifBlank { "viajero" }
    }
}

/** Result of one sign-in attempt, shown to the user. */
sealed interface ResultadoLogin {
    data class Exito(val usuario: Usuario) : ResultadoLogin
    data class Fallo(val motivo: String) : ResultadoLogin
}

/**
 * Sign-in delegated to Google: Credential Manager opens Google's own account screen (Google asks
 * for the credentials, not the app), and the Google ID token is verified by Firebase Authentication.
 */
class AuthViewModel : ViewModel() {
    private val auth = FirebaseAuth.getInstance()

    var usuario by mutableStateOf(auth.currentUser?.toUsuario()); private set
    var cargando by mutableStateOf(false); private set
    var resultado by mutableStateOf<ResultadoLogin?>(null); private set

    /** [context] must be an Activity: Google's account screen is shown over it. */
    fun loginConGoogle(context: Context) {
        if (cargando) return
        cargando = true
        resultado = null
        viewModelScope.launch {
            resultado = try {
                val option = GetSignInWithGoogleOption.Builder(context.getString(R.string.default_web_client_id)).build()
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                val credential = CredentialManager.create(context).getCredential(context, request).credential
                if (credential !is CustomCredential ||
                    credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    ResultadoLogin.Fallo("Google devolvió un tipo de credencial inesperado")
                } else {
                    val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    val user = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await().user
                        ?: error("Firebase no devolvió el usuario")
                    val u = user.toUsuario()
                    usuario = u
                    ResultadoLogin.Exito(u)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ResultadoLogin.Fallo(motivo(e))
            } finally {
                cargando = false
            }
        }
    }

    /** Hides the result message; after a success this lets the user into the app. */
    fun cerrarResultado() {
        resultado = null
    }

    fun cerrarSesion(context: Context) {
        auth.signOut()
        usuario = null
        resultado = null
        // also forget the chosen account, so next time Google asks again
        viewModelScope.launch {
            runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
        }
    }

    private fun motivo(e: Exception): String = when (e) {
        is GetCredentialCancellationException -> "Cancelaste el inicio de sesión con Google"
        is NoCredentialException -> "No hay una cuenta de Google disponible en este dispositivo"
        is GetCredentialException -> "Google no pudo iniciar sesión" + (e.errorMessage?.let { ": $it" } ?: "")
        is GoogleIdTokenParsingException -> "La respuesta de Google no es válida"
        is FirebaseNetworkException -> "Sin conexión a internet"
        is FirebaseAuthException -> "Firebase rechazó la cuenta: ${e.message ?: e.errorCode}"
        else -> e.message ?: "Error desconocido"
    }
}

private fun FirebaseUser.toUsuario() = Usuario(
    nombre = displayName.orEmpty(),
    email = email.orEmpty(),
    foto = photoUrl?.toString()
)

/** Waits for a Play services Task without an extra library. */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
        val error = task.exception
        if (error != null) cont.resumeWithException(error)
        else if (task.isCanceled) cont.cancel()
        else cont.resume(task.result)
    }
}
