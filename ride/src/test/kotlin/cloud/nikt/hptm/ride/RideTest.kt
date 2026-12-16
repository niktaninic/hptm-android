package cloud.nikt.hptm.ride

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RideTest {
    private fun simple(loop: Boolean = false) = Ride(
        name = "test", loop = loop,
        samples = Samples(
            t = doubleArrayOf(0.0, 1.0, 2.0),
            lat = doubleArrayOf(54.0, 54.001, 54.002),
            lon = doubleArrayOf(18.0, 18.0, 18.002),
            v = doubleArrayOf(0.0, 10.0, 20.0),
            heading = doubleArrayOf(350.0, 10.0, 90.0),
            accuracy = doubleArrayOf(4.0, 4.0, 4.0),
            alt = doubleArrayOf(10.0, 10.0, 10.0),
        ),
        segments = listOf(Segment(0.0, "Gdańska", 50, "city"), Segment(1.5, "A1", 140, "motorway")),
    )

    @Test fun interpolatesBetweenSamples() {
        val p = simple().positionAt(0.5)
        assertEquals(54.0005, p.lat, 1e-9)
        assertEquals(5.0, p.v, 1e-9)
        assertEquals(0.25, p.progress, 1e-9)
    }

    @Test fun headingThroughNorth() {
        assertEquals(0.0, simple().positionAt(0.5).heading, 1e-9)
        assertEquals(350.0, angleLerp(10.0, 330.0, 0.5), 1e-9)
    }

    @Test fun staysOnLastSampleAfterEnd() {
        val p = simple().positionAt(99.0)
        assertEquals(54.002, p.lat, 1e-9)
        assertEquals(1.0, p.progress, 1e-9)
    }

    @Test fun loopWraps() {
        val p = simple(loop = true).positionAt(2.5)
        assertEquals(54.0005, p.lat, 1e-9)
    }

    @Test fun segments() {
        assertEquals(0, simple().positionAt(1.0).segment)
        assertEquals(1, simple().positionAt(1.7).segment)
    }

    @Test fun jsonRoundTrip() {
        val p = Ride.fromJson(simple().toJson())
        assertEquals(3, p.size)
        assertEquals("A1", p.segments[1].road)
        assertEquals("motorway", p.segments[1].roadClass)
    }

    @Test fun jsonFromServerWithUnknownFields() {
        val text = """{"version":1,"id":"x","something":"new","samples":{"t":[0,1],"lat":[1,2],"lon":[1,2],"v":[0,1],"heading":[0,0],"accuracy":[3,3],"alt":[0,0]},"segments":[{"from":0,"road":"A1","limit":140,"class":"motorway"}]}"""
        val r = Ride.fromJson(text)
        assertEquals(2, r.size)
        assertEquals("motorway", r.segments[0].roadClass)
    }

    @Test fun badTimeRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            Ride(samples = Samples(doubleArrayOf(0.0, 0.0), DoubleArray(2), DoubleArray(2), DoubleArray(2), DoubleArray(2), DoubleArray(2), DoubleArray(2)))
        }
    }

    @Test fun clockRateAndPause() {
        var ms = 0L
        val c = Clock { ms }
        assertEquals(0.0, c.time(), 0.0)
        c.start(); ms = 2000
        assertEquals(2.0, c.time(), 1e-9)
        c.setRate(5.0); ms = 3000
        assertEquals(7.0, c.time(), 1e-9)
        c.pause(); ms = 10_000
        assertEquals(7.0, c.time(), 1e-9)
        c.start(); c.seek(1.0); ms = 11_000
        assertEquals(6.0, c.time(), 1e-9)
    }

    @Test fun playerFinishes() {
        var ms = 0L
        val p = Player(simple(), Clock { ms }.also { it.start() })
        assertFalse(p.finished)
        ms = 2500
        assertTrue(p.finished)
        assertEquals(54.002, p.position().lat, 1e-9)
    }

    @Test fun demoCircleHasConstantSpeedAndReturnsToStart() {
        val c = Demo.circle(52.23, 21.01, 300.0, 50.0)
        assertEquals(50.0, c.positionAt(10.0).kmh, 1e-6)
        assertEquals(52.23 + 300.0 / 6_371_000.0 * 180 / Math.PI, c.positionAt(0.0).lat, 1e-9)
    }
}
