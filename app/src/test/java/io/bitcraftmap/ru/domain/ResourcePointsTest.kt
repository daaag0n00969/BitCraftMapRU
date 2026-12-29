package io.bitcraftmap.ru.domain

import com.google.common.truth.Truth.assertThat
import io.bitcraftmap.ru.data.ResourcePoint
import org.junit.Test

class ResourcePointsTest {
    @Test
    fun clustersVisiblePointsWhenZoomedOut() {
        val points = listOf(
            ResourcePoint(1, 100.0, 100.0),
            ResourcePoint(1, 110.0, 105.0),
            ResourcePoint(1, 5000.0, 5000.0),
        )
        val viewport = MapViewport(0.0, 1000.0, 0.0, 1000.0)
        val zoomedIn = ResourcePoints.markers(points, -0.4, viewport, 0)
        val zoomedOut = ResourcePoints.markers(points, -3.5, viewport, 0)
        assertThat(zoomedIn).hasSize(2)
        assertThat(zoomedOut).hasSize(1)
        assertThat(zoomedOut.single().count).isEqualTo(2)
    }
}
