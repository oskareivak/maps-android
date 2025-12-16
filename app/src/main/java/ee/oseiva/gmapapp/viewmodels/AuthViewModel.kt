package ee.oseiva.gmapapp.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import ee.oseiva.gmapapp.api.AccountService
import ee.oseiva.gmapapp.api.GpsSessionService
import ee.oseiva.gmapapp.api.NetworkResult
import ee.oseiva.gmapapp.dal.AppDatabase
import ee.oseiva.gmapapp.domain.GpsSession
import ee.oseiva.gmapapp.utility.Network
import ee.oseiva.gmapapp.utility.SyncManager
import kotlinx.coroutines.launch

class AuthViewModel(application: Application) : AndroidViewModel(application) {

//    private val sessionDao = AppDatabase.Companion.getInstance(application).gpsSessionDao
//    private val locationDao = AppDatabase.Companion.getInstance(application).gpsLocationDao
    private val context: Context = application
    private val accountService = AccountService(context)
    private val gpsSessionService = GpsSessionService(context)

    private val sharedPreferences = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    // UI State
    var email by mutableStateOf(sharedPreferences.getString("_email", "") ?: "")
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

//         Use the following to force logout.

//        sharedPreferences.edit().apply {
//            remove("_jwt")
//            remove("_refreshToken")
//            remove("_email")
//            apply()
//        }
//        isLoggedIn = false
    }

    fun register() {
        if (!Network.isInternetAvailable(getApplication())) {
            errorMessage = "No internet connection."
            return
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            successMessage = null

            val result = accountService.registerAsync(firstName, lastName, email, password)

            when (result) {
                is NetworkResult.Success -> {
                    sharedPreferences.edit().apply {
                        putString("_email", email)
                        putString("_jwt", result.data.jwt)
                        putString("_refreshToken", result.data.refreshToken)
                        commit()
                    }
                    isLoggedIn = true
                    showTimedSuccessMessage("Registration successful!")
                    clearForm()
                    isLoading = false
                }
                is NetworkResult.Error -> {
                    val message = result.messages.joinToString("\n")
                    errorMessage = "Registration failed:\n$message"
                    isLoading = false
                }
            }
        }
    }

    fun login() {
        if (!Network.isInternetAvailable(getApplication())) {
            errorMessage = "No internet connection."
            return
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            successMessage = null

            val result = accountService.loginAsync(email, password)

            when (result) {
                is NetworkResult.Success -> {
                    sharedPreferences.edit().apply {
                        putString("_email", email)
                        putString("_jwt", result.data.jwt)
                        putString("_refreshToken", result.data.refreshToken)
                        commit()
                    }
                    isLoggedIn = true
                    showTimedSuccessMessage("Login successful!")
                    clearForm()
                    isLoading = false
                }
                is NetworkResult.Error -> {
                    val message = result.messages.joinToString("\n")
                    errorMessage = "Login failed:\n$message"
                    isLoading = false
                }
            }
        }
    }

    fun logout() {
        if (!Network.isInternetAvailable(getApplication())) {
            errorMessage = "No internet connection."
            return
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            successMessage = null

            val refreshToken = sharedPreferences.getString("_refreshToken", "") ?: ""
            val result = accountService.logoutAsync(refreshToken)

            when (result) {
                is NetworkResult.Success -> {
                    sharedPreferences.edit().apply {
                        remove("_jwt")
                        remove("_email")
                        remove("_refreshToken")
                        email = ""
                        commit()
                    }
                    isLoggedIn = false
                    showTimedSuccessMessage("Logout successful!")
                    sessions = emptyList()
                    isLoading = false
                }
                is NetworkResult.Error -> {
                    sharedPreferences.edit().apply {
                        remove("_jwt")
                        remove("_refreshToken")
                        remove("_email")
                        email = ""
                        commit()
                    }
                    isLoggedIn = false
                    val message = result.messages.joinToString("\n")
                    errorMessage = "Logout failed:\n$message"
                    isLoading = false
                }
            }
        }
    }

    private fun clearForm() {
//        email = ""
        password = ""
        firstName = ""
        lastName = ""
    }

    fun clearMessages() {
        errorMessage = null
        successMessage = null
    }

    private fun showTimedSuccessMessage(message: String) {
        viewModelScope.launch {
            successMessage = message
            kotlinx.coroutines.delay(3000L)
            successMessage = null
        }
    }
}