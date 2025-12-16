package ee.oseiva.gmapapp.api

import android.content.Context
import android.util.Log
import ee.oseiva.gmapapp.domain.GpsLocation
import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.isSuccess
import io.ktor.util.reflect.typeInfo
import kotlinx.serialization.Serializable

@Serializable
data class AddGpsSessionResponse (
    val locationsAdded: Int = 0,
    val locationsReceived: Int = 0,
    val gpsSessionId: String = ""
)

class GpsLocationService(context: Context) : EntityService<GpsLocation>(
    context = context,
    basePath = "GpsLocations",
    type = typeInfo<GpsLocation>()
) {
    suspend fun getAllAsync(gpsSessionId: String): NetworkResult<List<GpsLocation>> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Get,
            path = "GpsLocations/Session/$gpsSessionId"
        )

        return if (response.status.isSuccess()) {
            val data = response.body(type) as List<GpsLocation>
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

    suspend fun addAsync(gpsLocation: GpsLocation, gpsSessionId: String): NetworkResult<AddGpsSessionResponse> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Post,
            path = "GpsLocations/$gpsSessionId",
            body = gpsLocation
        )
        return if (response.status.isSuccess()) {
            val data = response.body<AddGpsSessionResponse>()
            NetworkResult.Success(data)
        } else {
            val error = try {
                response.body<ApiErrorResponse>()
            } catch(e: Exception) {
                ApiErrorResponse(listOf("Raw Error: $e"))
            }
            NetworkResult.Error(error.messages, response.status.value)
        }
    }

    // TODO: implement later
//    suspend fun addBulkAsync(gpsLocation: GpsLocation, gpsSessionId: String): NetworkResult<GpsLocation> {
//        val response: HttpResponse = makeRequest(
//            method = HttpMethod.Post,
//            path = "GpsLocations/${gpsLocation.id}",
//            body = gpsLocation
//        )
//        return if (response.status.isSuccess()) {
//            val data = response.body(type) as GpsLocation
//            NetworkResult.Success(data)
//        } else {
//            val error = try {
//                response.body<ApiErrorResponse>()
////            } catch(e: Exception) {
////                ApiErrorResponse(listOf("Error parsing response"))
////            }
//            } catch(e: Exception) {
//                // If standard parse fails, return the raw text so we know why!
//                ApiErrorResponse(listOf("Raw Error: $e"))
//            }
//            NetworkResult.Error(error.messages, response.status.value)
//        }
//    }
}