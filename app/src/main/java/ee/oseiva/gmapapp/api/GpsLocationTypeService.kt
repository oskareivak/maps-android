package ee.oseiva.gmapapp.api

import android.content.Context
import ee.oseiva.gmapapp.domain.GpsLocationType
import io.ktor.util.reflect.typeInfo

class GpsLocationTypeService(context: Context) : EntityService<GpsLocationType>(
    context = context,
    basePath = "GpsLocationTypes",
    type = typeInfo<GpsLocationType>()
)