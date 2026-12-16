package cloud.nikt.hptm

import cloud.nikt.hptm.i18n.t
import android.content.Context
import cloud.nikt.hptm.ride.Samples
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * nagrania na dysku. nic nie siedzi tylko w ramie:
 *  - w trakcie jazdy każda próbka leci od razu do `current.csv` (flush co 5, fsync co 30)
 *  - „zakończ” zamienia go na `pending/<id>.csv` + `<id>.name` i dopiero wtedy coś próbuje wysłać
 *  - wysłane = usunięte, niewysłane czekają (ponawianie w AppModel), odrzucone przez serwer → `.rejected`
 *  - jak apka / telefon padnie w trakcie, przy następnym starcie `current.csv` staje się „przerwanym nagraniem”
 *
 * id nadaje telefon, więc ponowiona wysyłka po zerwanym połączeniu nie zrobi na serwerze duplikatu.
 */
object Recordings {
    private lateinit var dir: File
    private val pendingDir get() = File(dir, "pending").apply { mkdirs() }
    private val current get() = File(dir, "current.csv")

    private var out: BufferedWriter? = null
    private var stream: FileOutputStream? = null
    private var lines = 0

    fun init(ctx: Context) {
        if (::dir.isInitialized) return
        dir = File(ctx.filesDir, "recordings").apply { mkdirs() }
    }

    @Synchronized
    fun start() {
        close()
        stream = FileOutputStream(current, false)
        out = stream!!.bufferedWriter()
        lines = 0
    }

    /** t (s), lat, lon, v (m/s), kurs, dokładność, wysokość */
    @Synchronized
    fun append(t: Double, lat: Double, lon: Double, v: Double, heading: Double, acc: Double, alt: Double) {
        val w = out ?: return
        w.write("$t,$lat,$lon,$v,$heading,$acc,$alt\n")
        lines++
        if (lines % 5 == 0) w.flush()
        if (lines % 30 == 0) runCatching { stream?.fd?.sync() }
    }

    @Synchronized
    private fun close() {
        runCatching { out?.flush(); stream?.fd?.sync(); out?.close() }
        out = null
        stream = null
    }

    /** koniec nagrywania: save = do kolejki wysyłki, inaczej do kosza. zwraca id albo null (za krótkie / wyrzucone). */
    @Synchronized
    fun finish(name: String, save: Boolean): String? {
        close()
        val f = current
        if (!f.exists()) return null
        if (!save || f.useLines { it.count() } < 10) {
            f.delete()
            return null
        }
        val id = newId()
        File(pendingDir, "$id.name").writeText(name)
        if (!f.renameTo(File(pendingDir, "$id.csv"))) {
            f.copyTo(File(pendingDir, "$id.csv"), overwrite = true)
            f.delete()
        }
        return id
    }

    /** po padzie w trakcie nagrywania: to, co zdążyło się zapisać, idzie do wysłania */
    fun recoverInterrupted(recording: Boolean) {
        if (recording || !current.exists()) return
        finish(t("przerwane nagranie") + " " + SimpleDateFormat("dd.MM HH:mm", Locale.ROOT).format(Date(current.lastModified())), save = true)
    }

    fun pending(): List<String> =
        pendingDir.listFiles { f -> f.name.endsWith(".csv") }.orEmpty().sortedBy { it.lastModified() }.map { it.nameWithoutExtension }

    fun rejected(): Int = pendingDir.listFiles { f -> f.name.endsWith(".rejected") }.orEmpty().size

    fun name(id: String): String = File(pendingDir, "$id.name").takeIf { it.exists() }?.readText() ?: ""

    fun samples(id: String): Samples {
        val cols = Array(7) { ArrayList<Double>() }
        var last = Double.NEGATIVE_INFINITY
        File(pendingDir, "$id.csv").forEachLine { line ->
            val p = line.split(',')
            if (p.size != 7) return@forEachLine // urwana ostatnia linia po padzie
            val v = p.map { it.toDoubleOrNull() ?: return@forEachLine }
            if (v[0] <= last) return@forEachLine
            last = v[0]
            for (i in 0 until 7) cols[i] += v[i]
        }
        return Samples(
            cols[0].toDoubleArray(), cols[1].toDoubleArray(), cols[2].toDoubleArray(), cols[3].toDoubleArray(),
            cols[4].toDoubleArray(), cols[5].toDoubleArray(), cols[6].toDoubleArray(),
        )
    }

    fun done(id: String) {
        File(pendingDir, "$id.csv").delete()
        File(pendingDir, "$id.name").delete()
    }

    /** serwer powiedział „nie” (np. krzywe dane) - nie męczymy go dalej, ale pliku nie kasujemy */
    fun reject(id: String) {
        File(pendingDir, "$id.csv").renameTo(File(pendingDir, "$id.rejected"))
    }

    private fun newId(): String {
        val abc = "abcdefghijklmnopqrstuvwxyz0123456789"
        val r = SecureRandom()
        return (1..15).map { abc[r.nextInt(abc.length)] }.joinToString("")
    }
}
