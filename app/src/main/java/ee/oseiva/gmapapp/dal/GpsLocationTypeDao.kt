package ee.oseiva.gmapapp.dal

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import ee.oseiva.gmapapp.domain.GpsLocationType
import kotlinx.coroutines.flow.Flow

@Dao
interface GpsLocationTypeDao {

    @Upsert
    suspend fun upsert(gpsLocationType: GpsLocationType)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(vararg gpsLocationType: GpsLocationType)

    @Update
    fun update(vararg gpsLocationType: GpsLocationType)

    @Delete
    fun delete(vararg gpsLocationType: GpsLocationType)

    @Query("SELECT * FROM gpsLocationType")
    fun getAll(): Flow<List<GpsLocationType>>
}