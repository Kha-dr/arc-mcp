package com.danielealbano.androidremotecontrolmcp.services.accessibility

import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Snapshot of the last compact diff screen output for incremental diffing.
 *
 * @property packageName Package name of the active/primary window for this snapshot.
 * @property lines Rendered compact element lines (`[idx] role "label" (node_id)`).
 */
data class CompactScreenSnapshot(
    val packageName: String,
    val lines: List<String>,
)

/**
 * Thread-safe single-slot cache storing the last rendered compact screen lines
 * for incremental screen diffing in [CompactDiffFormatter].
 */
interface CompactScreenDiffCache {
    fun get(): CompactScreenSnapshot?

    fun update(
        packageName: String,
        lines: List<String>,
    )

    fun clear()
}

@Singleton
class CompactScreenDiffCacheImpl
    @Inject
    constructor() : CompactScreenDiffCache {
        private val current = AtomicReference<CompactScreenSnapshot?>(null)

        override fun get(): CompactScreenSnapshot? = current.get()

        override fun update(
            packageName: String,
            lines: List<String>,
        ) {
            current.set(CompactScreenSnapshot(packageName = packageName, lines = lines.toList()))
        }

        override fun clear() {
            current.set(null)
        }
    }
