package ee.oseiva.gmapapp.export

import android.util.Xml
import ee.oseiva.gmapapp.domain.GpsLocation
import ee.oseiva.gmapapp.domain.GpsSession
import java.io.StringWriter

class GpxExporter {

    fun export(
        session: GpsSession,
        locations: List<GpsLocation>,
        resolveLocationType: (String) -> String
    ): String {

        val writer = StringWriter()
        val xml = Xml.newSerializer()

        xml.setOutput(writer)
        xml.startDocument("UTF-8", true)

        xml.startTag(null, "gpx")
        xml.attribute(null, "version", "1.1")
        xml.attribute(null, "creator", "GMapApp")
        xml.attribute(null, "xmlns", "http://www.topografix.com/GPX/1/1")

        // ---- METADATA ----
        xml.startTag(null, "metadata")
        writeTag(xml, "name", session.name)
        writeTag(xml, "time", session.recordedAt)
        xml.endTag(null, "metadata")

        // ---- WAYPOINTS (WP / CP) ----
        locations
            .filter { resolveLocationType(it.gpsLocationTypeId) != "LOC" }
            .forEach { loc ->
//                xml.startTag(null, "wpt")
//                xml.attribute(null, "lat", loc.latitude.toString())
//                xml.attribute(null, "lon", loc.longitude.toString())
//
//                writeTag(xml, "ele", loc.altitude.toString())
//                writeTag(xml, "time", loc.recordedAt)
//                writeTag(xml, "name", resolveLocationType(loc.gpsLocationTypeId))
//
//                xml.endTag(null, "wpt")

                xml.startTag(null, "wpt")
                xml.attribute(null, "lat", loc.latitude.toString())
                xml.attribute(null, "lon", loc.longitude.toString())

                writeTag(xml, "ele", loc.altitude.toString())
                writeTag(xml, "time", loc.recordedAt)
                writeTag(xml, "name", resolveLocationType(loc.gpsLocationTypeId))
                writeTag(xml, "type", "Checkpoint")
                writeTag(xml, "sym", "Flag")

                xml.endTag(null, "wpt")
            }

        // ---- TRACK ----
        xml.startTag(null, "trk")
        writeTag(xml, "name", session.name)

        xml.startTag(null, "trkseg")

        locations
            .filter { resolveLocationType(it.gpsLocationTypeId) == "LOC" }
            .forEach { loc ->
                xml.startTag(null, "trkpt")
                xml.attribute(null, "lat", loc.latitude.toString())
                xml.attribute(null, "lon", loc.longitude.toString())

                writeTag(xml, "ele", loc.altitude.toString())
                writeTag(xml, "time", loc.recordedAt)

                xml.endTag(null, "trkpt")
            }

        xml.endTag(null, "trkseg")
        xml.endTag(null, "trk")
        xml.endTag(null, "gpx")

        xml.endDocument()
        xml.flush()

        return writer.toString()
    }

    private fun writeTag(
        xml: org.xmlpull.v1.XmlSerializer,
        tag: String,
        value: String
    ) {
        xml.startTag(null, tag)
        xml.text(value)
        xml.endTag(null, tag)
    }
}