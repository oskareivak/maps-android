package ee.oseiva.gmapapp.dal

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import ee.oseiva.gmapapp.domain.GpsSession
import kotlinx.coroutines.flow.Flow

@Dao
interface GpsSessionDao {

    @Upsert
    suspend fun upsert(gpsSession: GpsSession)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(gpsSession: GpsSession): Long

    @Update
    fun update(vararg gpsSession: GpsSession)

    @Delete
    fun delete(vararg gpsSession: GpsSession)

    @Query("SELECT * FROM gpsSession WHERE isDeleted = 0")
    fun getAll(): Flow<List<GpsSession>>

    @Query("SELECT * FROM gpsSession WHERE localId = :id")
    suspend fun getByLocalId(id: Int): GpsSession

    @Query("SELECT * FROM gpsSession WHERE isSynced = 0")
    suspend fun getUnsyncedSessions(): List<GpsSession>

    @Query("SELECT * FROM gpsSession WHERE isFinalSynced = 0")
    suspend fun getFinalUnsyncedSessions(): List<GpsSession>

    @Query("""
        UPDATE gpsSession 
        SET 
            name = :newName, 
            description = :newDescription 
        WHERE localId = :sessionId
    """)
    suspend fun updateNameAndDescription(
        sessionId: Int,
        newName: String,
        newDescription: String
    )

    @Query("UPDATE gpsSession SET id = :backendId, isSynced = 1 WHERE localId = :localId")
    suspend fun updateBackendIdAndMarkSessionSynced(localId: Int, backendId: String)

    @Query("SELECT * FROM gpsSession WHERE localId = :localId LIMIT 1")
    suspend fun getSessionByLocalId(localId: Int): GpsSession

    @Query("SELECT id FROM gpsSession WHERE localId = :localId LIMIT 1")
    suspend fun getSessionBackendIdByLocalId(localId: Int): String

    @Query("DELETE FROM gpsSession")
    suspend fun clearTable()

    @Query("UPDATE gpsSession SET isDeleted = 1 WHERE localId = :localId")
    suspend fun markDeleted(localId: Int)

    @Query("SELECT * FROM gpsSession WHERE isDeleted = 1")
    suspend fun getSessionsWhichAreMarkedDeleted(): List<GpsSession>

    @Query("SELECT * FROM gpsSession WHERE updateInBackend = 1")
    suspend fun getSessionsToUpdateInBackend(): List<GpsSession>

    @Query("UPDATE gpsSession SET updateInBackend = 1 WHERE localId = :localId")
    suspend fun markEdited(localId: Int)

    @Query("UPDATE gpsSession SET updateInBackend = 0 WHERE localId = :localId")
    suspend fun markNotEdited(localId: Int)
}