package com.creuzerm.printimposer

import com.creuzerm.printimposer.pdf.SourceDocumentLoader
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/** Copies of opened files are size-capped and cleaned up once a newer document is open. */
class InputCacheTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun boundedCopy_copiesSmallFilesWhole_andStopsOnHugeOnes() {
        val small = ByteArray(150_000) { (it % 251).toByte() }
        val out = ByteArrayOutputStream()
        assertTrue(SourceDocumentLoader.copyBounded(ByteArrayInputStream(small), out, 150_000))
        assertArrayEquals(small, out.toByteArray())

        val big = ByteArrayOutputStream()
        assertFalse(SourceDocumentLoader.copyBounded(ByteArrayInputStream(ByteArray(300_000)), big, 100_000))
        assertTrue(big.size() <= 100_000)
    }

    @Test
    fun pruning_keepsTheOpenDocumentAndRecentCopies() {
        val cache = temp.newFolder("cache")
        val now = 10_000_000L
        fun file(dir: String, name: String, ageMs: Long) =
            File(cache, "$dir/$name").apply {
                parentFile!!.mkdirs()
                writeText("x")
                setLastModified(now - ageMs)
            }
        val open = file("inputs", "src_open.pdf", ageMs = 3_600_000)
        val oldInput = file("inputs", "src_old.pdf", ageMs = 3_600_000)
        val oldShared = file("shared", "src_shared.jpg", ageMs = 3_600_000)
        val stillCopying = file("inputs", "src_new.pdf", ageMs = 5_000)
        val export = file("exports", "out.pdf", ageMs = 3_600_000)

        val deleted = SourceDocumentLoader.pruneInputCache(cache, keep = listOf(open), nowMs = now)

        assertEquals(2, deleted)
        assertTrue(open.exists())
        assertFalse(oldInput.exists())
        assertFalse(oldShared.exists())
        assertTrue(stillCopying.exists())
        assertTrue("exports are handled elsewhere", export.exists())
    }

    @Test
    fun pruning_leavesFilesThatARenderStillReads() {
        val cache = temp.newFolder("cache")
        val now = 10_000_000L
        val rendering = File(cache, "inputs/img_page1.jpg").apply {
            parentFile!!.mkdirs()
            writeText("x")
            setLastModified(now - 3_600_000)
        }
        val open = File(cache, "inputs/src_open.pdf").apply { writeText("x"); setLastModified(now - 3_600_000) }

        SourceDocumentLoader.pin(listOf(rendering))
        try {
            SourceDocumentLoader.pruneInputCache(cache, keep = listOf(open), nowMs = now)
            assertTrue("a render in progress keeps its files", rendering.exists())
        } finally {
            SourceDocumentLoader.unpin(listOf(rendering))
        }

        SourceDocumentLoader.pruneInputCache(cache, keep = listOf(open), nowMs = now)
        assertFalse("once the render ends the file can go", rendering.exists())
        assertTrue(open.exists())
    }

    @Test
    fun pinning_isCounted_soOneFinishedUserDoesNotFreeAFileAnotherStillNeeds() {
        val cache = temp.newFolder("cache")
        val now = 10_000_000L
        val shared = File(cache, "inputs/img_shared.jpg").apply {
            parentFile!!.mkdirs()
            writeText("x")
            setLastModified(now - 3_600_000)
        }

        // A load and a render both hold the same file.
        SourceDocumentLoader.pin(listOf(shared))
        SourceDocumentLoader.pin(listOf(shared))
        SourceDocumentLoader.unpin(listOf(shared))
        SourceDocumentLoader.pruneInputCache(cache, keep = emptyList(), nowMs = now)
        assertTrue("still pinned by the other user", shared.exists())

        SourceDocumentLoader.unpin(listOf(shared))
        SourceDocumentLoader.pruneInputCache(cache, keep = emptyList(), nowMs = now)
        assertFalse(shared.exists())
    }
}
