package ee.oseiva.gmapapp.api

import android.content.ContentValues.TAG
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import ee.oseiva.gmapapp.utility.SyncManager
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.Serializable

@Serializable
data class LoginDto(
    val jwt: String = "",
    val refreshToken: String = ""
)

@Serializable
private data class RefreshTokenRequest(
    val jwt: String,
    val refreshToken: String
)

@Serializable
data class ApiErrorResponse(
    val messages: List<String>
)

sealed class NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>()
    data class Error(val messages: List<String>, val statusCode: Int) : NetworkResult<Nothing>()
}

abstract class BaseService(
    private val context: Context,
    private val apiVersion: String
) {

    protected val client: HttpClient = BackendApiKtorSingleton.client

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    companion object {
        const val API_BASE_URL = "https://sportmap.akaver.com/api/"
    }

    protected suspend fun makeRequest(
        method: HttpMethod,
        path: String,
        body: Any? = null
    ): HttpResponse {
        val token = sharedPreferences.getString("_jwt", null)

        val response: HttpResponse = client.request("$API_BASE_URL$apiVersion$path") {
            this.method = method
            if (token != null) {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

        // Handle 401 - try to refresh token and retry
        if (response.status == HttpStatusCode.Unauthorized) {
            val jwt = sharedPreferences.getString("_jwt", null)
            val refreshToken = sharedPreferences.getString("_refreshToken", null)

            if (jwt != null && refreshToken != null) {
                val newTokens = renewRefreshToken(jwt, refreshToken)

                if (newTokens != null) {
                    sharedPreferences.edit().apply {
                        putString("_jwt", newTokens.jwt)
                        putString("_refreshToken", newTokens.refreshToken)
                        commit()
                    }

                    // Retry original request with new token
                    return client.request("$API_BASE_URL$apiVersion$path") {
                        this.method = method
                        header(HttpHeaders.Authorization, "Bearer ${newTokens.jwt}")
                        if (body != null) {
                            contentType(ContentType.Application.Json)
                            setBody(body)
                        }
                    }
                }
            }
        }

        return response
    }

    private suspend fun renewRefreshToken(jwt: String, refreshToken: String): LoginDto? {
        val newUrl = "https://sportmap.akaver.com/api/v2/Account/RenewRefreshToken"
        return try {
            val response: HttpResponse = client.post(newUrl) {
                contentType(ContentType.Application.Json)
                setBody(RefreshTokenRequest(jwt = jwt, refreshToken = refreshToken))
            }

            if (response.status.value <= 300) {
                response.body<LoginDto>()
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    protected suspend inline fun <reified T> handleResponse(response: HttpResponse): NetworkResult<T> {
        return if (response.status.isSuccess()) {
            // Parse the expected DTO
            NetworkResult.Success(response.body())
        } else {
            // Try to parse the specific error JSON
            val errorMessages = try {
                response.body<ApiErrorResponse>().messages
            } catch (e: Exception) {
                // Fallback if parsing the error JSON fails
                listOf("An unknown error occurred: ${response.status.value}")
            }
            NetworkResult.Error(errorMessages, response.status.value)
        }
    }
}