package ee.oseiva.gmapapp.api

import android.content.Context
import android.util.Log
import io.ktor.client.call.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.util.reflect.*
import kotlinx.serialization.Serializable

interface DomainId {
    val id: String
}

@Serializable
data class ResultObject<T>(
    val statusCode: Int,
    val data: T? = null,
    val errors: List<String>? = null
)

open class EntityService<TEntity : DomainId>(
    context: Context,
    private val basePath: String,
    protected val type: TypeInfo
) : BaseService(context, apiVersion = "v1/") {

    open suspend fun getAllAsync(): NetworkResult<List<TEntity>> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Get,
            path = basePath
        )

        return if (response.status.isSuccess()) {
            val data = response.body(type) as List<TEntity>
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

    open suspend fun getAsync(id: String): NetworkResult<TEntity> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Get,
            path = "$basePath/$id"
        )

        return if (response.status.isSuccess()) {
            val data = response.body(type) as TEntity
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

    suspend fun deleteAsync(id: String): NetworkResult<TEntity> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Delete,
            path = "$basePath/$id"
        )

        return if (response.status.isSuccess()) {
            val data = response.body(type) as TEntity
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

    suspend fun addAsync(entity: TEntity): NetworkResult<TEntity> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Post,
            path = basePath,
            body = entity
        )
//        val rawErrorBody = response.bodyAsText()
//        Log.e("API_DEBUG", "HTTP ${response.status.value} for ${response.call.request.url}")
//        Log.e("API_DEBUG", "Raw Body: $rawErrorBody")
        return if (response.status.isSuccess()) {
            val data = response.body(type) as TEntity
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

    suspend fun updateAsync(entity: TEntity): NetworkResult<TEntity> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Put,
            path = "$basePath/${entity.id}",
            body = entity
        )

        return if (response.status.isSuccess()) {
//            val data = response.body(type) as TEntity
//            NetworkResult.Success(data)
            val data = if (response.status == HttpStatusCode.NoContent) {
                entity
            } else {
                response.body(type) as TEntity
            }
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