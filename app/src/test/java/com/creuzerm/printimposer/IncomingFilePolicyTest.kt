package com.creuzerm.printimposer

import com.creuzerm.printimposer.security.IncomingFilePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Other apps must not be able to make Print Imposer open its own private files. */
class IncomingFilePolicyTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val ownAuthorities = setOf("com.creuzerm.printimposer.fileprovider")
    private fun allowed(scheme: String?, authority: String?) =
        IncomingFilePolicy.isAllowedExternalUri(scheme, authority) { it in ownAuthorities }

    @Test
    fun contentLinksFromOtherApps_areAllowed() {
        assertTrue(allowed("content", "com.android.providers.downloads.documents"))
        assertTrue(allowed("CONTENT", "media"))
    }

    @Test
    fun fileLinks_otherSchemes_andBlankAuthorities_areRefused() {
        assertFalse(allowed("file", null))
        assertFalse(allowed("file", ""))
        assertFalse(allowed(null, "media"))
        assertFalse(allowed("https", "example.com"))
        assertFalse(allowed("content", null))
        assertFalse(allowed("content", " "))
    }

    @Test
    fun ownFileProvider_isRefused_evenWhenDisguised() {
        assertFalse(allowed("content", "com.creuzerm.printimposer.fileprovider"))
        assertFalse(allowed("content", "0@com.creuzerm.printimposer.fileprovider"))
        assertFalse(allowed("content", "media;com.creuzerm.printimposer.fileprovider"))
    }

    @Test
    fun stagedPaths_mustBeFilesInsideTheShareFolder() {
        val cache = temp.newFolder("cache")
        val shared = IncomingFilePolicy.sharedStagingDir(cache).apply { mkdirs() }
        val good = File(shared, "src_1.pdf").apply { writeText("x") }
        val privateFile = File(temp.newFolder("shared_prefs"), "settings.xml").apply { writeText("secret") }
        val sibling = File(cache, "inputs/src_2.pdf").apply { parentFile!!.mkdirs(); writeText("x") }
        val sneaky = File(shared, "../inputs/src_2.pdf")
        val missing = File(shared, "nope.pdf")

        val kept = IncomingFilePolicy.filterStagedPaths(
            cache,
            listOf(good, privateFile, sibling, sneaky, missing, shared).map { it.path },
        )

        assertEquals(listOf(good.canonicalFile), kept.map { it.canonicalFile })
    }

    @Test
    fun extensionsFromUntrustedNames_areShortAlphanumerics() {
        assertEquals("pdf", IncomingFilePolicy.safeExtension("Report.PDF", "jpg"))
        assertEquals("jpeg", IncomingFilePolicy.safeExtension("photo.jpeg", "jpg"))
        assertEquals("jpg", IncomingFilePolicy.safeExtension("evil./../x", "jpg"))
        assertEquals("jpg", IncomingFilePolicy.safeExtension("no_extension", "jpg"))
        assertEquals("jpg", IncomingFilePolicy.safeExtension("x.toolongext", "jpg"))
        assertEquals("pdf", IncomingFilePolicy.safeExtension(null, "pdf"))
    }
}
