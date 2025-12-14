package ee.oseiva.gmapapp.api

import android.content.Context
import ee.oseiva.gmapapp.domain.GpsSessionType
import io.ktor.util.reflect.typeInfo

class GpsSessionTypeService(context: Context) : EntityService<GpsSessionType>(
    context = context,
    basePath = "GpsSessionTypes",
    type = typeInfo<GpsSessionType>()
)