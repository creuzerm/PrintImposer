package com.creuzerm.printimposer

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import com.creuzerm.printimposer.pdf.SourceDocumentLoader
import com.creuzerm.printimposer.security.IncomingFilePolicy
import java.util.concurrent.Executors

/**
 * Headless share-target receiver for ACTION_SEND and ACTION_SEND_MULTIPLE.
 * Copies content:// streams off the main thread before forwarding staged paths to [MainActivity]
 * and calling finish() so no duplicate app instance spawns inside the sender's task.
 */
class ShareReceiverActivity : Activity() {

    private val ioExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming == null) {
            finish()
            return
        }
        // Only content:// links served by other apps; see IncomingFilePolicy.
        val uris = extractUris(incoming).filter { IncomingFilePolicy.isAllowedExternalUri(this, it) }
        incoming.action = null
        if (uris.isEmpty()) {
            finish()
            return
        }

        ioExecutor.execute {
            val sharedDir = IncomingFilePolicy.sharedStagingDir(cacheDir).apply { mkdirs() }
            val stagedPaths = ArrayList<String>(uris.size)
            var firstFailure: String? = null
            for ((idx, uri) in uris.withIndex()) {
                runCatching {
                    val mime = contentResolver.getType(uri).orEmpty().lowercase()
                    val name = SourceDocumentLoader.queryDisplayName(contentResolver, uri)
                        ?: if (mime.contains("pdf")) "shared_${idx + 1}.pdf" else "shared_${idx + 1}.jpg"
                    val fallbackExt = if (mime.contains("pdf")) "pdf" else "jpg"
                    val file = SourceDocumentLoader.copyUriToCache(contentResolver, uri, sharedDir, fallbackExt, name)
                    stagedPaths += file.absolutePath
                }.onFailure { err ->
                    if (firstFailure == null) firstFailure = err.message ?: "That file could not be opened."
                }
            }

            runOnUiThread {
                // Say why a shared file didn't open, instead of closing without a word.
                firstFailure?.let { Toast.makeText(applicationContext, it, Toast.LENGTH_LONG).show() }
                if (stagedPaths.isNotEmpty()) {
                    val launchIntent = Intent(this, MainActivity::class.java).apply {
                        action = ACTION_OPEN_STAGED
                        putStringArrayListExtra(EXTRA_STAGED_PATHS, stagedPaths)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    startActivity(launchIntent)
                }
                finish()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractUris(intent: Intent): List<Uri> {
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list.orEmpty()
            }
            else -> emptyList()
        }
    }

    override fun onDestroy() {
        ioExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        const val ACTION_OPEN_STAGED = "com.creuzerm.printimposer.ACTION_OPEN_STAGED"
        const val EXTRA_STAGED_PATHS = "extra_staged_paths"
    }
}
