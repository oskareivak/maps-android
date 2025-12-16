package ee.oseiva.gmapapp.api

import android.content.Context
import ee.oseiva.gmapapp.domain.GpsLocationType
import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.isSuccess
import io.ktor.util.reflect.typeInfo

class GpsLocationTypeService(context: Context) : EntityService<GpsLocationType>(
    context = context,
    basePath = "GpsLocationTypes",
    type = typeInfo<GpsLocationType>()
) {
    override suspend fun getAllAsync(): NetworkResult<List<GpsLocationType>> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Get,
            path = "GpsLocationTypes"
        )

        return if (response.status.isSuccess()) {
            val data = response.body<List<GpsLocationType>>()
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