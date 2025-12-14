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

    suspend fun getAllAsync(): List<TEntity> {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Get,
            path = basePath + "v1/"
        )
        return response.body(type)
    }

    suspend fun getAsync(id: String): TEntity {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Get,
            path = "$basePath/$id"
        )
        return response.body(type)
    }

    suspend fun deleteAsync(id: String) {
        makeRequest(
            method = HttpMethod.Delete,
            path = "$basePath/$id"
        )
    }

    suspend fun addAsync(entity: TEntity): TEntity {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Post,
            path = basePath,
            body = entity
        )
        return response.body(type)
    }

    suspend fun updateAsync(entity: TEntity): TEntity {
        val response: HttpResponse = makeRequest(
            method = HttpMethod.Put,
            path = "$basePath/${entity.id}",
            body = entity
        )
        return response.body(type)
    }
}