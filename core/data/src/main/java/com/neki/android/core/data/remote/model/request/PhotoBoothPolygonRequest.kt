package com.neki.android.core.data.remote.model.request

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PhotoBoothPolygonRequest(
    @SerialName("coordinates") val coordinates: List<Coordinate>,
    @SerialName("brandIds") val brandIds: List<Long>,
    @SerialName("userLocation") val userLocation: Coordinate? = null,
)

@Serializable
data class Coordinate(
    @SerialName("longitude") val longitude: Double,
    @SerialName("latitude") val latitude: Double,
)

/** (경도, 위도) 쌍을 [Coordinate]로 바꾼다 */
internal fun Pair<Double, Double>.toCoordinate(): Coordinate = Coordinate(longitude = first, latitude = second)
