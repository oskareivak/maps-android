package ee.oseiva.gmapapp.api

import android.content.Context
import ee.oseiva.gmapapp.domain.GpsLocationType
import ee.oseiva.gmapapp.domain.GpsSessionType
import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.isSuccess
import io.ktor.util.reflect.typeInfo

class GpsSessionTypeService(context: Context) : EntityService<GpsSessionType>(
    context = context,
    basePath = "GpsSessionTypes",
    type = typeInfo<GpsSessionType>()
) {
    override suspend fun getAllAsync(): NetworkResult<List<GpsSessionType>> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Get,
            path = "GpsSessionTypes"
        )

        return if (response.status.isSuccess()) {
            val data = response.body<List<GpsSessionType>>()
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