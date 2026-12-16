package cloud.nikt.hptm

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** a recording has to survive no network and an app crash mid-drive - everything lives on disk */
@RunWith(RobolectricTestRunner::class)
class RecordingsTest {
    private fun ride(n: Int) {
        Recordings.start()
        for (i in 0 until n) Recordings.append(100.0 + i, 52.2 + i * 1e-4, 21.0, 10.0, 90.0, 4.0, 100.0)
    }

    @Test fun savedToDiskBeforeUpload() {
        Recordings.init(ApplicationProvider.getApplicationContext())
        Recordings.pending().forEach { Recordings.done(it) }
        ride(30)
        val id = Recordings.finish("do pracy", save = true)
        assertNotNull(id)
        assertEquals(listOf(id), Recordings.pending())
        assertEquals("do pracy", Recordings.name(id!!))
        val s = Recordings.samples(id)
        assertEquals(30, s.t.size)
        assertEquals(52.2 + 29e-4, s.lat.last(), 1e-9)
        Recordings.done(id)
        assertTrue(Recordings.pending().isEmpty())
    }

    @Test fun tooShortOrDiscarded() {
        Recordings.init(ApplicationProvider.getApplicationContext())
        Recordings.pending().forEach { Recordings.done(it) }
        ride(5)
        assertNull(Recordings.finish("x", save = true))
        ride(50)
        assertNull(Recordings.finish("x", save = false))
        assertTrue(Recordings.pending().isEmpty())
    }

    @Test fun crashMidRideIsRecovered() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Recordings.init(ctx)
        Recordings.pending().forEach { Recordings.done(it) }
        ride(40)
        // crash: nobody called finish, and the last line is cut off
        File(ctx.filesDir, "recordings/current.csv").appendText("140.0,52.3,21.0,1")
        Recordings.recoverInterrupted(recording = false)
        val ids = Recordings.pending()
        assertEquals(1, ids.size)
        assertTrue(Recordings.name(ids[0]).startsWith(cloud.nikt.hptm.i18n.t("przerwane nagranie")))
        assertEquals(40, Recordings.samples(ids[0]).t.size) // the cut-off line is skipped
    }
}
