package ee.oseiva.gmapapp.api

import android.content.Context
import ee.oseiva.gmapapp.domain.GpsSession
import io.ktor.util.reflect.typeInfo

class GpsSessionService(context: Context) : EntityService<GpsSession>(
    context = context,
    basePath = "GpsSessions",
    type = typeInfo<GpsSession>(),
)