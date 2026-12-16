package cloud.nikt.hptm.ui

import cloud.nikt.hptm.server.Place
import org.junit.Assert.assertEquals
import org.junit.Test

class AlongTest {
    // line heading north: 0,0 → 0.1° lat (~11.1 km) → 0.2° (~22.2 km)
    private val line = listOf(listOf(54.0, 18.7), listOf(54.1, 18.7), listOf(54.2, 18.7))

    @Test fun pointsOrderedAlongLine() {
        val a = along(line, Place(lat = 54.05, lon = 18.701))
        val b = along(line, Place(lat = 54.15, lon = 18.699))
        assertEquals(5560.0, a, 100.0)
        assertEquals(16680.0, b, 100.0)
    }
}
