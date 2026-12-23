package com.creuzerm.printimposer.security

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Rules for files that other apps hand to Print Imposer.
 *
 * `MainActivity` and `ShareReceiverActivity` are exported, so any installed app can start them
 * with any URI or extra. Without these checks another app could make Print Imposer open its own
 * private files (a "confused deputy") and then export or share them.
 *
 * - URIs from Share and Open with must be `content://` links served by another app's provider:
 *   no `file://`, and nothing served by this app's own `FileProvider`.
 * - Staged file paths passed to `MainActivity` must sit inside the share-staging cache folder
 *   that `ShareReceiverActivity` writes to.
 * - File extensions taken from a provider's display name are reduced to short alphanumerics,
 *   so a crafted name cannot add path separators to the cache file name.
 */
object IncomingFilePolicy {

    const val SCHEME_CONTENT = "content"
    const val SHARED_STAGING_DIR = "shared"

    fun isAllowedExternalUri(context: Context, uri: Uri?): Boolean {
        if (uri == null) return false
        val pm = context.packageManager
        val ownPackage = context.packageName
        return isAllowedExternalUri(uri.scheme, uri.authority) { authority ->
            authority == ownPackage ||
                runCatching { pm.resolveContentProvider(authority, 0)?.packageName == ownPackage }
                    .getOrDefault(false)
        }
    }

    fun isAllowedExternalUri(
        scheme: String?,
        authority: String?,
        isOwnAuthority: (String) -> Boolean,
    ): Boolean {
        if (!SCHEME_CONTENT.equals(scheme, ignoreCase = true)) return false
        val authorities = authority
            // A cross-user content URI looks like "10@com.example.provider".
            ?.substringAfter('@')
            ?.split(';')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        if (authorities.isEmpty()) return false
        return authorities.none(isOwnAuthority)
    }

    fun sharedStagingDir(cacheDir: File): File = File(cacheDir, SHARED_STAGING_DIR)

    /** True when [candidate] resolves (after `..` and symlinks) to a file inside [directory]. */
    fun isInsideDirectory(directory: File, candidate: File): Boolean {
        val dir = runCatching { directory.canonicalFile }.getOrNull() ?: return false
        val file = runCatching { candidate.canonicalFile }.getOrNull() ?: return false
        var parent: File? = file.parentFile
        while (parent != null) {
            if (parent == dir) return true
            parent = parent.parentFile
        }
        return false
    }

    /** Keeps only staged paths that are real files inside the share-staging folder. */
    fun filterStagedPaths(cacheDir: File, paths: List<String>): List<File> {
        val staging = sharedStagingDir(cacheDir)
        return paths.map { File(it) }.filter { it.isFile && isInsideDirectory(staging, it) }
    }

    /** An extension from an untrusted name: 1 to 6 letters or digits, else [fallback]. */
    fun safeExtension(originalName: String?, fallback: String): String {
        val ext = originalName?.substringAfterLast('.', "").orEmpty()
        return if (ext.matches(Regex("[A-Za-z0-9]{1,6}"))) ext.lowercase() else fallback
    }
}
