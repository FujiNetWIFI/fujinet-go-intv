package online.fujinet.go.intv

import java.io.File
import online.fujinet.go.intv.ui.HelpBlock
import online.fujinet.go.intv.ui.inline
import online.fujinet.go.intv.ui.parseHelp
import online.fujinet.go.intv.ui.searchHelp
import online.fujinet.go.intv.ui.slugOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpTest {
    private val source = File("src/main/assets/help.md").readText()
    private val topics = parseHelp(source)
    private val slugs = topics.flatMap { t -> listOf(t.slug) + t.blocks.filter { it.kind == HelpBlock.Kind.H2 }.map { slugOf(it.text) } }

    @Test fun everyLinkGoesSomewhere() {
        for (m in Regex("""]\(#(.+?)\)""").findAll(source)) assertTrue(m.value, m.groupValues[1] in slugs)
        val code = File("src/main/java").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        for (m in Regex("help = \"(.+?)\"|Screen.HELP, \"(.+?)\"").findAll(code))
            assertTrue(m.value, m.groupValues.drop(1).first { it.isNotEmpty() } in slugs)
        assertEquals("two headings the same", slugs.size, slugs.toSet().size)
    }

    @Test fun noMarkupIsLeftOver() {
        for (t in topics) for (b in t.blocks) {
            val shown = b.text.split('|').joinToString("|") { inline(it.trim()) {}.text }
            assertTrue(shown, listOf("**", "](", "<kbd>", "`").none { it in shown } || "`" !in b.text && "**" !in b.text)
        }
    }

    @Test fun searching() {
        assertEquals(8, topics.size)
        assertTrue(searchHelp(topics, "disc thumb").any { it.third.endsWith("The controllers on the screen") })
        assertTrue(searchHelp(topics, "zebra").isEmpty())
        assertTrue(searchHelp(topics, " ").isEmpty())
    }
}
