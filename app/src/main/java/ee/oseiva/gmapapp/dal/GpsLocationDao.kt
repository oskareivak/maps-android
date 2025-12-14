package ee.oseiva.gmapapp.dal

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import ee.oseiva.gmapapp.domain.GpsLocation
import kotlinx.coroutines.flow.Flow

@Dao
interface GpsLocationDao {

    @Upsert
    suspend fun upsert(gpsLocation: GpsLocation)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(vararg gpsLocation: GpsLocation)

    @Update
    fun update(vararg gpsLocation: GpsLocation)

    @Delete
    fun delete(vararg gpsLocation: GpsLocation)

    @Query("SELECT * FROM gpsLocation")
    fun getAll(): Flow<List<GpsLocation>>

    @Query("SELECT * FROM gpsLocation WHERE sessionId = :sessionId ORDER BY recordedAt ASC")
    fun getLocationsForSession(sessionId: Int): Flow<List<GpsLocation>>

    @Query("SELECT * FROM gpsLocation WHERE sessionId = :sessionId AND gpsLocationTypeId = '00000000-0000-0000-0000-000000000001' ORDER BY recordedAt ASC")
    fun getPathLocationsForSession(sessionId: Int): Flow<List<GpsLocation>>

    @Query("SELECT * FROM gpsLocation WHERE sessionId = :sessionId AND gpsLocationTypeId = '00000000-0000-0000-0000-000000000003' ORDER BY recordedAt ASC")
    fun getCPLocationsForSession(sessionId: Int): Flow<List<GpsLocation>>

    @Query("SELECT * FROM gpsLocation WHERE isSynced = 0")
    suspend fun getUnsyncedLocations(): List<GpsLocation>
}
