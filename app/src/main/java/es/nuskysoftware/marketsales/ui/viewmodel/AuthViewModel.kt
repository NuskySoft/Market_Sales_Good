package es.nuskysoftware.marketsales.ui.viewmodel

// Responsabilidad: Mantiene los estados y acciones de autenticación, recuperación y perfil que utiliza la interfaz.

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.FirebaseUser
import es.nuskysoftware.marketsales.data.repository.AuthRepository
import es.nuskysoftware.marketsales.data.repository.AuthResult
import es.nuskysoftware.marketsales.data.repository.AuthState
import es.nuskysoftware.marketsales.data.repository.SyncState
import es.nuskysoftware.marketsales.data.repository.MercadilloRepository
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val mercadilloRepository: MercadilloRepository
) : ViewModel() {

    companion object { private const val TAG = "AuthViewModel" }

    private val firebaseAuth = FirebaseAuth.getInstance()

    val authState: StateFlow<AuthState> = authRepository.authState
    val currentUser: StateFlow<FirebaseUser?> = authRepository.currentUser

    val restoreAllowed: StateFlow<Boolean?> get() = authRepository.restoreAllowed
    val restoreBlockMessage: StateFlow<String?> get() = authRepository.restoreBlockMessage

    val syncState: StateFlow<SyncState> get() = authRepository.syncState
    val downloadProgress: StateFlow<Int> get() = authRepository.downloadProgress
    val downloadMessage: StateFlow<String> get() = authRepository.downloadMessage

    init {
        Log.d(TAG, "AuthViewModel inicializado")
        testAuthConnection()

        // 🔁 Cuando termina una descarga/merge (Done), recalculamos estados automáticos
        viewModelScope.launch {
            syncState.collectLatest { state ->
                if (state == SyncState.Done) {
                    val uid = ConfigurationManager.getCurrentUserId()
                    if (!uid.isNullOrBlank() && uid != es.nuskysoftware.marketsales.utils.AppModePolicy.DEMO_USER_ID) {
                        try {
                            Log.d(TAG, "🔄 Sync Done → recalculando estados automáticos para $uid…")
                            mercadilloRepository.actualizarEstadosAutomaticos(uid)
                            Log.d(TAG, "✅ Recalculo de estados completado")
                        } catch (e: Exception) {
                            Log.e(TAG, "❌ Error recalculando estados tras sync", e)
                        }
                    }
                }
            }
        }
    }

    private fun testAuthConnection() {
        viewModelScope.launch {
            try {
                val connectionTest = authRepository.testConnection()
                val isAuthenticated = authRepository.isUserAuthenticated()
                val user = currentUser.value
                Log.d(TAG, "✅ DEBUG AuthViewModel - Test resultados:")
                Log.d(TAG, "   - Conexión Firebase: $connectionTest")
                Log.d(TAG, "   - Usuario autenticado: $isAuthenticated")
                Log.d(TAG, "   - Usuario actual: ${user?.email ?: "null"}")
            } catch (e: Exception) {
                Log.e(TAG, "Error en test de conexión", e)
            }
        }
    }

    /** Solicita el restablecimiento de contraseña y entrega el resultado a la pantalla de acceso. */
    fun enviarCorreoRestablecimiento(email: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            runCatching { authRepository.enviarCorreoRestablecimiento(email) }
                .also(onResult)
        }
    }

    // ---------- AUTENTICACIÓN ----------
    fun registerWithEmail(email: String, password: String) {
        viewModelScope.launch {
            Log.d(TAG, "ViewModel: Iniciando registro para $email")
            try {
                when (val result = authRepository.registerWithEmail(email, password)) {
                    is AuthResult.Success -> Log.d(TAG, "ViewModel: Registro ok - ${result.user?.email}")
                    is AuthResult.Error   -> Log.e(TAG, "ViewModel: Error en registro - ${result.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "ViewModel: Excepción no controlada en registro", e)
            }
        }
    }

    fun loginWithEmail(email: String, password: String) {
        viewModelScope.launch {
            Log.d(TAG, "ViewModel: Iniciando login para $email")
            try {
                when (val result = authRepository.loginWithEmail(email, password)) {
                    is AuthResult.Success -> {
                        Log.d(TAG, "ViewModel: Login ok - ${result.user?.email}")
                        val uid = ConfigurationManager.getCurrentUserId()
                        if (!uid.isNullOrBlank()) {
                            viewModelScope.launch { mercadilloRepository.actualizarEstadosAutomaticos(uid) }
                            // 🔹 Llamada a sincronización híbrida real (Room ↔ Firebase)
                            authRepository.refreshUserConfiguration()
                        }
                    }
                    is AuthResult.Error   -> Log.e(TAG, "ViewModel: Error en login - ${result.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "ViewModel: Excepción no controlada en login", e)
            }
        }
    }

    fun signInWithGoogle(idToken: String) {
        viewModelScope.launch {
            Log.d(TAG, "ViewModel: Iniciando Google Auth")
            try {
                when (val result = authRepository.signInWithGoogle(idToken)) {
                    is AuthResult.Success -> {
                        Log.d(TAG, "ViewModel: Google ok - ${result.user?.email}")
                        val uid = result.user?.uid ?: ConfigurationManager.getCurrentUserId()
                        if (!uid.isNullOrBlank()) {
                            viewModelScope.launch { mercadilloRepository.actualizarEstadosAutomaticos(uid) }
                            // 🔹 Llamada a sincronización híbrida real
                            authRepository.refreshUserConfiguration()
                        }
                    }
                    is AuthResult.Error -> Log.e(TAG, "ViewModel: Error Google - ${result.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "ViewModel: Excepción no controlada en Google Auth", e)
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            Log.d(TAG, "ViewModel: Iniciando logout")
            try {
                when (val result = authRepository.logout()) {
                    is AuthResult.Success -> {
                        Log.d(TAG, "ViewModel: Logout ok")
                        val uid = ConfigurationManager.getCurrentUserId()
                        if (!uid.isNullOrBlank()) {
                            viewModelScope.launch { mercadilloRepository.actualizarEstadosAutomaticos(uid) }
                            // 🔹 Refresca configuración tras logout (limpia cachés locales y estados)
                            authRepository.refreshUserConfiguration()
                        }
                    }
                    is AuthResult.Error   -> Log.e(TAG, "ViewModel: Error logout - ${result.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "ViewModel: Excepción no controlada en logout", e)
            }
        }
    }

    fun isUserAuthenticated(): Boolean = authRepository.isUserAuthenticated()

    fun clearAuthError() { Log.d(TAG, "ViewModel: Limpiando errores de autenticación") }

    // ---------- PERFIL ----------
    suspend fun updateUserProfile(displayName: String, email: String): Boolean {
        return try {
            val user = firebaseAuth.currentUser ?: return false
            val profileUpdates = UserProfileChangeRequest.Builder().setDisplayName(displayName).build()
            user.updateProfile(profileUpdates).await()
            user.reload().await()
            if (user.email != email) user.updateEmail(email).await()
            authRepository.updateUserProfileAndMarkDirty(user.uid, displayName, email)
            ConfigurationManager.updateUserConfiguration(
                displayName = displayName,
                usuarioEmail = email,
                usuarioId = user.uid,
                planUsuario = if (ConfigurationManager.getIsPremium()) "PREMIUM" else "FREE",
                isAuthenticated = true
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error actualizando perfil", e)
            false
        }
    }

    suspend fun updatePassword(currentPassword: String, newPassword: String): Boolean {
        return try {
            val user = firebaseAuth.currentUser ?: return false
            val email = user.email ?: return false
            val credential = EmailAuthProvider.getCredential(email, currentPassword)
            user.reauthenticate(credential).await()
            user.updatePassword(newPassword).await()
            Log.d(TAG, "✅ Contraseña actualizada correctamente")
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error cambiando contraseña", e)
            false
        }
    }

    // ---------- PREMIUM / RESTAURACIÓN ----------
    fun upgradeToPremiumAndRestore() {
        viewModelScope.launch {
            try {
                val ok = authRepository.updateUserPremium(true)
                if (ok) {
                    authRepository.refreshUserConfiguration()
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error al actualizar a Premium y restaurar", e)
            }
        }
    }

    suspend fun shouldShowDefaultUserWarning(): Boolean {
        return authRepository.shouldShowDefaultUserWarning()
    }
}


