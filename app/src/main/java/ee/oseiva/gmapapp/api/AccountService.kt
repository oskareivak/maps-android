package ee.oseiva.gmapapp.api

import android.content.Context
import io.ktor.client.call.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val firstName: String,
    val lastName: String
)

@Serializable
data class LogoutRequest(
    val refreshToken: String
)

@Serializable
data class LogoutResponse(
    val tokenDeleteCount: Int
)

class AccountService(context: Context) : BaseService(context, apiVersion = "v2/") {

    suspend fun loginAsync(email: String, password: String): NetworkResult<LoginDto> {
        val loginData = LoginRequest(email, password)
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Post,
            path = "v2/account/login",
            body = loginData
        )
        return handleResponse<LoginDto>(response)
    }

    suspend fun registerAsync(
        firstName: String,
        lastName: String,
        email: String,
        password: String
    ): NetworkResult<LoginDto> {
        val registerData = RegisterRequest(
            email = email,
            password = password,
            firstName = firstName,
            lastName = lastName
        )
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Post,
            path = "v2/account/register",
            body = registerData
        )
        return handleResponse<LoginDto>(response)
    }

    suspend fun logoutAsync(refreshToken: String): NetworkResult<LogoutResponse> {
        val logoutData = LogoutRequest(refreshToken)
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Post,
            path = "v2/account/logout",
            body = logoutData
        )
        return handleResponse<LogoutResponse>(response)
    }
}