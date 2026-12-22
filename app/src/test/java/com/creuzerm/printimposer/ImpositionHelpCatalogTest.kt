package com.creuzerm.printimposer

import com.creuzerm.printimposer.imposition.ImpositionHelpCatalog
import com.creuzerm.printimposer.imposition.ImpositionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImpositionHelpCatalogTest {

    @Test
    fun `help catalog covers every imposition mode and meets length and hygiene rules`() {
        val navModes = ImpositionHelpCatalog.navigationGuide.map { it.mode }.toSet()
        assertEquals(ImpositionMode.entries.toSet(), navModes)

        ImpositionMode.entries.forEach { mode ->
            assertTrue(
                "Mode $mode should have at least one help topic",
                ImpositionHelpCatalog.topicsFor(mode).isNotEmpty(),
            )
        }

        val windowsUserPathRegex = Regex("""[a-z]:\\users\\""", RegexOption.IGNORE_CASE)
        val forbiddenTokens = listOf("@gmail.com", "@yahoo.com", "@outlook.com", "/home/")
        for (topic in ImpositionHelpCatalog.topics) {
            assertTrue("Summary <= 180 chars for ${topic.id}", topic.summary.length <= 180)
            assertTrue("Non-empty whenToUse for ${topic.id}", topic.whenToUse.isNotBlank())
            assertTrue("Non-empty example for ${topic.id}", topic.example.isNotBlank())
            val combined = "${topic.title} ${topic.summary} ${topic.whenToUse} ${topic.example}".lowercase()
            assertTrue("No Windows user path in ${topic.id}", !windowsUserPathRegex.containsMatchIn(combined))
            for (bad in forbiddenTokens) {
                assertTrue("No PII/path token '$bad' in ${topic.id}", !combined.contains(bad))
            }
        }
    }
}
