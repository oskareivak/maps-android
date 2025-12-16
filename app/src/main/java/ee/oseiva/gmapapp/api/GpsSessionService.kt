package ee.oseiva.gmapapp.api

import android.content.Context
import androidx.room.Entity
import androidx.room.PrimaryKey
import ee.oseiva.gmapapp.domain.GpsSession
import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.isSuccess
import io.ktor.util.reflect.typeInfo
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class GpsSessionResponse (
    override val id: String = "", // Backend GUID
    val name: String,
    var description: String,
    val recordedAt: String,
    val duration: Double? = null,
    val speed: Double? = null,
    val distance: Double? = null,
    val climb: Double? = null,
    val descent: Double? = null,
    val paceMin: Double? = null,
    val paceMax: Double? = null,
    val gpsSessionType: String? = "",
) : DomainId

class GpsSessionService(context: Context) : EntityService<GpsSession>(
    context = context,
    basePath = "GpsSessions",
    type = typeInfo<GpsSession>(),
) {
    suspend fun getAllSessionsAsync(): NetworkResult<List<GpsSessionResponse>> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Get,
            path = "GpsSessions"
        )

        return if (response.status.isSuccess()) {
            val data = response.body<List<GpsSessionResponse>>()
            NetworkResult.Success(data)
        } else {
            val error = try {
                response.body<ApiErrorResponse>()
            } catch(e: Exception) {
                ApiErrorResponse(listOf("Error parsing response"))
            }
            NetworkResult.Error(error.messages, response.status.value)
        }
    }

    suspend fun getSessionAsync(id: String): NetworkResult<GpsSessionResponse> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Get,
            path = "GpsSessions/$id"
        )

        return if (response.status.isSuccess()) {
            val data = response.body<GpsSessionResponse>()
            NetworkResult.Success(data)
        } else {
            val error = try {
                response.body<ApiErrorResponse>()
            } catch(e: Exception) {
                ApiErrorResponse(listOf("Error parsing response"))
            }
            NetworkResult.Error(error.messages, response.status.value)
        }
    }
}