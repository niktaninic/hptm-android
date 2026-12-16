package cloud.nikt.hptm.server

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ServerTest {
    private val srv = MockWebServer()

    @Before fun start() = srv.start()
    @After fun stop() = srv.close()

    private fun api(token: String? = "tok") = Api({ srv.url("/").toString() }, { token })

    @Test fun pairingLink() {
        val l = PairingLink.parse("hptm://pair?s=https%3A%2F%2Fhptm.example.com&c=NZE5WRYQ")!!
        assertEquals("https://hptm.example.com", l.server)
        assertEquals("NZE5WRYQ", l.code)
        assertNull(PairingLink.parse("https://evil/pair?s=x&c=y"))
        assertNull(PairingLink.parse("hptm://pair?s=ftp%3A%2F%2Fx&c=y"))
    }

    @Test fun commandFromRealtime() {
        val c = Listener.parseCommand("""{"action":"update","record":{"id":"x","command":{"seq":5,"action":"drive","ride":"abc","rate":2,"from_s":0}}}""")!!
        assertEquals("drive", c.action)
        assertEquals("abc", c.ride)
        assertEquals(2.0, c.rate, 0.0)
        assertNull(Listener.parseCommand("""{"action":"update","record":{"id":"x","command":null}}"""))
        assertNull(Listener.parseCommand("śmieci"))
    }

    @Test fun pairAndCompute() = runTest {
        srv.enqueue(MockResponse.Builder().body("""{"token":"T1","record":{"id":"dev1","name":"x"}}""").build())
        val (t, id) = api(null).pair("KOD", "Pixel", "Pixel 9")
        assertEquals("T1", t); assertEquals("dev1", id)
        val pairReq = srv.takeRequest()
        assertEquals("/api/hptm/pair", pairReq.url.encodedPath)
        assertTrue(pairReq.body!!.utf8().contains("\"code\":\"KOD\""))

        srv.enqueue(MockResponse.Builder().body("""{"id":"r1","name":"A → B","summary":{"length_m":1000,"duration_s":60,"vmax_kmh":50,"avg_kmh":40,"stops":1,"source":"valhalla"},"line":[[54,18],[54.1,18.1]],"segments":[]}""").build())
        val r = api().compute(RideRequest(listOf(Place("A", lat = 54.0, lon = 18.0), Place("B", lat = 54.1, lon = 18.1)), profile = "crazy", roundTrip = true))
        assertEquals("r1", r.id); assertEquals(2, r.line.size); assertEquals(40.0, r.summary.avgKmh, 0.0)
        val req = srv.takeRequest()
        assertEquals("/api/hptm/rides", req.url.encodedPath)
        assertEquals("tok", req.headers["Authorization"])
        val body = req.body!!.utf8()
        assertTrue(body, body.contains("\"profile\":\"crazy\"") && body.contains("\"round_trip\":true"))
    }

    @Test fun errorWithServerMessage() = runTest {
        srv.enqueue(MockResponse.Builder().code(400).body("""{"message":"Kod nieważny albo już użyty"}""").build())
        try {
            api().pair("X", "a", "b")
            error("powinien rzucić")
        } catch (e: ServerError) {
            assertEquals(400, e.code)
            assertTrue(e.message!!.contains("Kod nieważny"))
        }
    }

    @Test fun rideForPlayback() = runTest {
        srv.enqueue(MockResponse.Builder().body("""{"version":1,"id":"r1","name":"x","loop":false,"samples":{"t":[0,1],"lat":[54,54.0001],"lon":[18,18],"v":[0,10],"heading":[0,0],"accuracy":[3,3],"alt":[0,0]},"segments":[{"from":0,"road":"A1","limit":140,"class":"motorway"}]}""").build())
        val r = api().ride("r1")
        assertEquals(2, r.size)
        assertEquals("/api/hptm/rides/r1", srv.takeRequest().url.encodedPath)
    }

    @Test fun savedRouteRoundTrip() = runTest {
        srv.enqueue(MockResponse.Builder().body("""{"id":"s1","name":"Dom","points":[{"name":"A","description":null,"lat":1,"lon":2}],"settings":{"profile":"calm","loop":true,"round_trip":false}}""").build())
        val s = api().saveRoute(SavedRoute(name = "Dom", points = listOf(Place("A", lat = 1.0, lon = 2.0)), settings = RouteSettings("calm", loop = true)))
        assertEquals("s1", s.id); assertEquals("calm", s.settings.profile)
        val req = srv.takeRequest()
        assertEquals("/api/collections/routes/records", req.url.encodedPath)
        val body = req.body!!.utf8()
        assertTrue(body, !body.contains("\"id\"") && body.contains("\"round_trip\":false"))
    }

    @Test fun newRideFields() {
        val r = json.decodeFromString(RideResult.serializer(), """{"id":"r","summary":{"length_m":1000,"duration_s":60,"traffic":0.69,"overtakes":5},"departure":"2026-12-18T15:30:00Z","live":true}""")
        assertEquals(5, r.summary.overtakes)
        assertEquals("duży ruch", trafficLabel(r.summary.traffic))
        assertTrue(r.live)
        // a stop at a point goes to the server as stop_s
        val body = json.encodeToString(RideRequest.serializer(), RideRequest(points = listOf(Place("a", lat = 1.0, lon = 2.0, stopS = 600.0, kind = "fuel"), Place("b", lat = 1.0, lon = 3.0)), departure = "2026-12-18T15:30:00Z"))
        assertTrue(body, body.contains("\"stop_s\":600.0") && body.contains("\"kind\":\"fuel\"") && body.contains("\"departure\""))
    }

    @Test fun scheduleAndStations() = runTest {
        srv.enqueue(MockResponse.Builder().body("{}").build())
        api().schedule("dev1", Scheduled(ride = "r1", at = "2026-12-18T06:30:00Z"))
        val req = srv.takeRequest()
        assertEquals("/api/hptm/devices/dev1/schedule", req.url.encodedPath)
        assertTrue(req.body!!.utf8().contains("\"at\":\"2026-12-18T06:30:00Z\""))

        srv.enqueue(MockResponse.Builder().body("""{"stations":[{"name":"Orlen","lat":54.0,"lon":18.7,"km":12.3,"off":40}]}""").build())
        val st = api().stations("r1")
        assertEquals("Orlen", st.single().name)
        assertEquals(12.3, st.single().km, 0.0)

        srv.enqueue(MockResponse.Builder().body("""{"id":"dev1","scheduled":null}""").build())
        assertNull(api().scheduled("dev1"))
    }
}
