package ee.oseiva.gmapapp.dal

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import ee.oseiva.gmapapp.domain.GpsLocation
import ee.oseiva.gmapapp.domain.GpsLocationType
import ee.oseiva.gmapapp.domain.GpsSession
import ee.oseiva.gmapapp.domain.GpsSessionType

@Database(
    entities = [
        GpsSession::class,
        GpsLocation::class,
        GpsSessionType::class,
        GpsLocationType::class]
    , version = 2
)
abstract class AppDatabase : RoomDatabase() {
    abstract val gpsLocationDao: GpsLocationDao
    abstract val gpsLocationTypeDao: GpsLocationTypeDao
    abstract val gpsSessionDao: GpsSessionDao
    abstract val gpsSessionTypeDao: GpsSessionTypeDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "sportmap.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}