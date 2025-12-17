package ee.oseiva.gmapapp.dal

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import ee.oseiva.gmapapp.domain.GpsLocationType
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

    @Query("DELETE FROM gpsSessionType")
    suspend fun clearTable()

    @Query("""
        UPDATE GpsSessionType 
        SET name = :name, description = :descr, paceMin = :paceMin, paceMax = :paceMax 
        WHERE id = :backendId
    """)
    suspend fun updateViaBackendId(
        backendId: String,
        name: String,
        descr: String,
        paceMin: Int,
        paceMax: Int
    ): Int // Number of rows affected

    @Transaction
    suspend fun upsertViaBackendId(item: GpsSessionType) {
        val rowsAffected = updateViaBackendId(
            item.id,
            item.name,
            item.description,
            item.paceMin.toInt(),
            item.paceMax.toInt()
        )

        // If no rows were updated, it means the ID doesn't exist, so insert
        if (rowsAffected == 0) {
            insert(item)
        }
    }
}