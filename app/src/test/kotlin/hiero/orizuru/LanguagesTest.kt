package hiero.orizuru

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** Checks every values-<language>/strings.xml against the English one, so that a translation can't break the app. */
class LanguagesTest {
    private val res = File("src/main/res")

    /** Languages the project keeps up to date itself. Others may have gaps, which are shown in English. */
    private val complete = setOf("values-pt-rBR")

    /** Name to its texts: one for a string, one for each quantity of a plural. */
    private fun texts(folder: String): Map<String, Map<String, String>> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, "$folder/strings.xml")).documentElement
        fun children(e: Element) = (0 until e.childNodes.length).mapNotNull { e.childNodes.item(it) as? Element }
        return children(root).associate { e ->
            e.getAttribute("name") to if (e.tagName == "plurals") children(e).associate { it.getAttribute("quantity") to it.textContent } else mapOf("" to e.textContent)
        }
    }

    private fun placeholders(s: String) = Regex("%(\\d+\\$[.\\d]*[a-z])").findAll(s.replace("%%", "")).map { it.value }.toSortedSet()

    private val english = texts("values")
    private val languages = res.list()!!.filter { it.startsWith("values-") && File(res, "$it/strings.xml").exists() }.sorted()

    @Test fun translationsFitTheEnglishTexts() {
        val wrong = ArrayList<String>()
        for (l in languages) for ((name, forms) in texts(l)) {
            val original = english[name]
            if (original == null) { wrong += "$l: \"$name\" does not exist in English"; continue }
            if (("" in forms) != ("" in original)) { wrong += "$l: \"$name\" must be a ${if ("" in original) "string" else "plurals"}"; continue }
            if ("" !in forms && "other" !in forms) wrong += "$l: \"$name\" needs the quantity \"other\""
            val wanted = placeholders(original.values.last())
            for ((form, text) in forms) {
                val where = "$l: \"$name\"" + if (form.isEmpty()) "" else " ($form)"
                if (text.isBlank()) wrong += "$where is empty"
                if (placeholders(text) != wanted) wrong += "$where needs the placeholders $wanted and has ${placeholders(text)}"
                if (Regex("(?<!\\\\)'").containsMatchIn(text)) wrong += "$where has an apostrophe without \\ before it"
            }
        }
        assertTrue(wrong.joinToString("\n", "\n"), wrong.isEmpty())
    }

    @Test fun ourOwnLanguagesAreComplete() {
        for (l in languages) {
            val missing = english.keys - texts(l).keys
            if (l in complete) assertEquals("$l misses texts", emptySet<String>(), missing)
            else if (missing.isNotEmpty()) println("$l: ${missing.size} of ${english.size} texts are shown in English: ${missing.joinToString()}")
        }
        assertTrue(languages.containsAll(complete))
    }
}
