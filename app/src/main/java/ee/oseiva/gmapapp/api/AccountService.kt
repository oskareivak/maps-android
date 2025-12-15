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

    suspend fun loginAsync(email: String, password: String): LoginDto {
        val loginData = LoginRequest(email, password)
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Post,
            path = "v2/account/login",
            body = loginData
        )
        return response.body()
    }

    suspend fun registerAsync(
        firstName: String,
        lastName: String,
        email: String,
        password: String
    ): LoginDto {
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
        return response.body()
    }

    suspend fun logoutAsync(refreshToken: String): LogoutResponse {
        val logoutData = LogoutRequest(refreshToken)
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Post,
            path = "v2/account/logout",
            body = logoutData
        )
        return response.body()
    }
}