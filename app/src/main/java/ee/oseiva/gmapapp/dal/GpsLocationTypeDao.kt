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

    @Query("SELECT * FROM gpsLocationType")
    fun getAllList(): List<GpsLocationType>

    @Query("SELECT * FROM GpsLocationType WHERE id = :id")
    suspend fun getById(id: String): GpsLocationType

    @Query("DELETE FROM gpsLocationType")
    suspend fun clearTable()

    @Query("""
        UPDATE GpsLocationType 
        SET name = :name, description = :descr 
        WHERE id = :backendId
    """)
    suspend fun updateViaBackendId(
        backendId: String,
        name: String,
        descr: String
    ): Int // Number of rows affected

    @Transaction
    suspend fun upsertViaBackendId(item: GpsLocationType) {
        val rowsAffected = updateViaBackendId(
            item.id,
            item.name,
            item.description
        )

        // If no rows were updated, it means the ID doesn't exist, so insert
        if (rowsAffected == 0) {
            insert(item)
        }
    }
}