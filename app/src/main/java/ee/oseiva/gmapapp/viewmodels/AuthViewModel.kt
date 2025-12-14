package ee.oseiva.gmapapp.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ee.oseiva.gmapapp.api.AccountService
import ee.oseiva.gmapapp.api.GpsSessionService
import ee.oseiva.gmapapp.domain.GpsSession
import kotlinx.coroutines.launch

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val context: Context = application
    private val accountService = AccountService(context)
    private val gpsSessionService = GpsSessionService(context)

    private val sharedPreferences = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    // UI State
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var firstName by mutableStateOf("")
    var lastName by mutableStateOf("")
    var isLoading by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)
    var successMessage by mutableStateOf<String?>(null)
    var isLoggedIn by mutableStateOf(false)
    var sessions by mutableStateOf<List<GpsSession>>(emptyList())

    init {
        // Check if already logged in
        val jwt = sharedPreferences.getString("_jwt", null)
        isLoggedIn = jwt != null

        // Use the following to force logout.
//        sharedPreferences.edit().apply {
//            remove("_jwt")
//            remove("_refreshToken")
//            apply()
//        }
//        isLoggedIn = false
    }

    fun register() {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            successMessage = null

            try {
                val loginDto = accountService.registerAsync(
                    firstName = firstName,
                    lastName = lastName,
                    email = email,
                    password = password
                )

                // Save tokens
                sharedPreferences.edit().apply {
                    putString("_jwt", loginDto.jwt)
                    putString("_refreshToken", loginDto.refreshToken)
                    apply()
                }

                isLoggedIn = true
                successMessage = "Registration successful!"
                clearForm()

            } catch (e: Exception) {
                errorMessage = "Registration failed: ${e.message}"
            } finally {
                isLoading = false
            }
        }
    }

    fun login() {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            successMessage = null

            try {
                val loginDto = accountService.loginAsync(
                    email = email,
                    password = password
                )

                // Save tokens
                sharedPreferences.edit().apply {
                    putString("_jwt", loginDto.jwt)
                    putString("_refreshToken", loginDto.refreshToken)
                    apply()
                }

                isLoggedIn = true
                successMessage = "Login successful!"
                clearForm()

            } catch (e: Exception) {
                errorMessage = "Login failed: ${e.message}"
            } finally {
                isLoading = false
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null

            try {
                val refreshToken = sharedPreferences.getString("_refreshToken", "") ?: ""
                accountService.logoutAsync(refreshToken)

                // Clear tokens
                sharedPreferences.edit().apply {
                    remove("_jwt")
                    remove("_refreshToken")
                    apply()
                }

                isLoggedIn = false
                successMessage = "Logout successful!"
                sessions = emptyList()

            } catch (e: Exception) {
                errorMessage = "Logout failed: ${e.message}"
            } finally {
                isLoading = false
            }
        }
    }

//    fun getAllSessions() {
//        viewModelScope.launch {
//            isLoading = true
//            errorMessage = null
//
//            try {
//                sessions = gpsSessionService.getAllAsync()
//                successMessage = "Loaded ${sessions.size} sessions"
//            } catch (e: Exception) {
//                errorMessage = "Failed to load sessions: ${e.message}"
//            } finally {
//                isLoading = false
//            }
//        }
//    }
//
//    fun getSession(id: String) {
//        viewModelScope.launch {
//            isLoading = true
//            errorMessage = null
//
//            try {
//                val session = gpsSessionService.getAsync(id)
//                successMessage = "Loaded session: ${session.name}"
//            } catch (e: Exception) {
//                errorMessage = "Failed to load session: ${e.message}"
//            } finally {
//                isLoading = false
//            }
//        }
//    }
//
//    fun createSession(session: GpsSession) {
//        viewModelScope.launch {
//            isLoading = true
//            errorMessage = null
//
//            try {
//                val created = gpsSessionService.addAsync(session)
//                successMessage = "Created session: ${created.name}"
//                getAllSessions() // Refresh list
//            } catch (e: Exception) {
//                errorMessage = "Failed to create session: ${e.message}"
//            } finally {
//                isLoading = false
//            }
//        }
//    }
//
//    fun updateSession(session: GpsSession) {
//        viewModelScope.launch {
//            isLoading = true
//            errorMessage = null
//
//            try {
//                val updated = gpsSessionService.updateAsync(session)
//                successMessage = "Updated session: ${updated.name}"
//                getAllSessions() // Refresh list
//            } catch (e: Exception) {
//                errorMessage = "Failed to update session: ${e.message}"
//            } finally {
//                isLoading = false
//            }
//        }
//    }
//
//    fun deleteSession(id: String) {
//        viewModelScope.launch {
//            isLoading = true
//            errorMessage = null
//
//            try {
//                gpsSessionService.deleteAsync(id)
//                successMessage = "Deleted session"
//                getAllSessions() // Refresh list
//            } catch (e: Exception) {
//                errorMessage = "Failed to delete session: ${e.message}"
//            } finally {
//                isLoading = false
//            }
//        }
//    }

    private fun clearForm() {
        email = ""
        password = ""
        firstName = ""
        lastName = ""
    }

    fun clearMessages() {
        errorMessage = null
        successMessage = null
    }
}