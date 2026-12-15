package com.andrerinas.headunitrevived.aap.protocol.messages

import android.location.Location
import com.andrerinas.headunitrevived.aap.protocol.proto.Sensors
import com.google.protobuf.Message

class LocationUpdateEvent(location: Location)
    : SensorEvent(Sensors.SensorType.LOCATION_VALUE, makeProto(location)) {

    companion object {
        private fun makeProto(location: Location): Message {
            return Sensors.SensorBatch.newBuilder().also {
                it.addLocationData(
                        Sensors.SensorBatch.LocationData.newBuilder().apply {
                            timestamp = location.time
                            latitude = (location.latitude * 1E7).toInt()
                            longitude = (location.longitude * 1E7).toInt()
                            // The optional fields go only when the fix carries them. A fix without a
                            // bearing (slow or standing) used to send 0, which the phone reads as
                            // "heading north" and swings the map arrow; a missing speed read as a
                            // stop. Ported from Open Headunit bb477237.
                            if (location.hasAltitude()) {
                                altitude = (location.altitude * 1E2).toInt()
                            }
                            if (location.hasBearing()) {
                                bearing = (location.bearing * 1E6).toInt()
                            }
                            if (location.hasSpeed()) {
                                // AA expects speed in mm/s (m/s * 1000)
                                speed = (location.speed * 1E3).toInt()
                            }
                            // Required by sensors.proto, so it is always set (0 when the fix has none,
                            // as before); build() would throw without it.
                            accuracy = (location.accuracy * 1E3).toInt()
                        }
                )
            }.build()
        }
    }
}
