package ee.oseiva.gmapapp.dal

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import ee.oseiva.gmapapp.domain.GpsSessionType
import kotlinx.coroutines.flow.Flow

@Dao
interface GpsSessionTypeDao {

    @Upsert
    suspend fun upsert(gpsSessionType: GpsSessionType)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(vararg gpsSessionType: GpsSessionType)

    @Update
    fun update(vararg gpsSessionType: GpsSessionType)

    @Delete
    fun delete(vararg gpsSessionType: GpsSessionType)

    @Query("SELECT * FROM gpsSessionType")
    fun getAll(): Flow<List<GpsSessionType>>
}