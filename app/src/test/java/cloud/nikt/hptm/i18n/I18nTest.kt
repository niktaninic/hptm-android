package cloud.nikt.hptm.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class I18nTest {
    /** every t("…") in the sources has an english entry (same idea as the panel's i18n-check) */
    @Test fun everyTextHasEnglish() {
        val keys = linkedSetOf<String>()
        File("src/main/java").walkTopDown().filter { it.extension == "kt" && it.name !in setOf("I18n.kt", "En.kt") }.forEach { f ->
            val s = f.readText()
            Regex("""(?<![\w.])t\(""").findAll(s).forEach { m ->
                var i = m.range.last + 1
                var depth = 0
                val arg = StringBuilder()
                while (i < s.length) {
                    val c = s[i]
                    if (c == '"') {
                        var e = i + 1
                        while (s[e] != '"' || s[e - 1] == '\\') e++
                        arg.append(s, i, e + 1); i = e + 1; continue
                    }
                    if (c in "({[") depth++
                    if (c in ")}]") { if (depth == 0) break; depth-- }
                    if (c == ',' && depth == 0) break
                    arg.append(c); i++
                }
                Regex(""""((?:[^"\\]|\\.)*)"""").findAll(arg).forEach { lit ->
                    if (!Regex("""[=!]=\s*$""").containsMatchIn(arg.substring(0, lit.range.first))) keys += lit.groupValues[1].replace("\\\"", "\"")
                }
            }
        }
        assertTrue("too few texts found (${keys.size}) - is the scanner broken?", keys.size > 100)
        val missing = keys.filter { it !in EN }
        assertTrue("without english:\n" + missing.joinToString("\n"), missing.isEmpty())
    }

    /**
     * a literal passed straight to a UI call skips the dictionary (that's how "prędkość" on the chart slipped through).
     * units and names that are the same in both languages are fine.
     */
    @Test fun noRawTextInUi() {
        val allowed = setOf("km", "min", "h", "HPTM", "STOP", "panel")
        val call = Regex("""\b(Text|Caps|HButton|Toggle|CheckRow|SectionTitle|Stat|Notice|Brand|SaveDialog)\(\s*(?:null,\s*|"[0-9]*",\s*)?"((?:[^"\\]|\\.)*)"""")
        val raw = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.flatMap { f ->
            call.findAll(f.readText()).mapNotNull { m ->
                val text = m.groupValues[2].replace(Regex("""\$\{[^}]*}|\$\w+"""), " ")
                val words = Regex("""\p{L}{2,}""").findAll(text).map { it.value }.filter { it !in allowed }.toList()
                if (words.isEmpty()) null else "${f.name}: ${m.value}"
            }
        }.toList()
        assertTrue("texts in the UI without t():\n" + raw.joinToString("\n"), raw.isEmpty())
    }

    @Test fun placeholdersAndFallback() {
        I18n.set("en", save = false)
        assertEquals("paired with x.pl", t("sparowano z {server}", "server" to "x.pl"))
        assertEquals("nie ma tego w słowniku", t("nie ma tego w słowniku"))
        I18n.set("pl", save = false)
        assertEquals("sparowano z x.pl", t("sparowano z {server}", "server" to "x.pl"))
    }
}
