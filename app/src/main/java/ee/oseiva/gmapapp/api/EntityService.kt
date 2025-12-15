package ee.oseiva.gmapapp.api

import android.content.Context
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
    private val type: TypeInfo
) : BaseService(context, apiVersion = "v1/") {

    suspend fun getAllAsync(): NetworkResult<List<TEntity>> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Get,
            path = basePath + "v1/"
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

    suspend fun getAsync(id: String): NetworkResult<TEntity> {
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

    suspend fun updateAsync(entity: TEntity): NetworkResult<TEntity> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Put,
            path = "$basePath/${entity.id}",
            body = entity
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
}