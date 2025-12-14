package ee.oseiva.gmapapp.api

import android.content.Context
import ee.oseiva.gmapapp.domain.GpsLocation
import io.ktor.util.reflect.typeInfo

class GpsLocationService(context: Context) : EntityService<GpsLocation>(
    context = context,
    basePath = "GpsLocations",
    type = typeInfo<GpsLocation>()
)