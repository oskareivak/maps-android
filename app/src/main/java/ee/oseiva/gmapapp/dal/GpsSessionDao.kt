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

    @Query("SELECT * FROM gpsSession")
    fun getAll(): Flow<List<GpsSession>>

    @Query("SELECT * FROM gpsSession WHERE isSynced = 0")
    suspend fun getUnsyncedSessions(): List<GpsSession>

    @Query("""
        UPDATE gpsSession 
        SET 
            name = :newName, 
            description = :newDescription 
        WHERE id = :sessionId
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
}