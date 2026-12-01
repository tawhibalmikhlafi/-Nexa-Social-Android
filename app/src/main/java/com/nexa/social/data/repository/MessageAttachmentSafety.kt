package com.nexa.social.data.repository

import java.io.File

/**
 * Only application-owned temporary copies may be removed after send/cancellation.
 * Canonical paths reject traversal and symlinks out of the app's private directories.
 */
internal fun isOwnedMessageAttachment(candidate: File, filesDir: File, cacheDir: File): Boolean =
    runCatching {
        val target = candidate.canonicalFile.path
        listOf(filesDir, cacheDir).any { root ->
            val prefix = root.canonicalFile.path.trimEnd(File.separatorChar) + File.separator
            target.startsWith(prefix)
        }
    }.getOrDefault(false)
