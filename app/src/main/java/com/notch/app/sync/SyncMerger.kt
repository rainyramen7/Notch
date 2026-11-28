package com.notch.app.sync

import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity

data class MergeResult(
    val mergedChildren: List<ChildEntity>,
    val mergedEntries: List<EntryEntity>,
    val localChanged: Boolean,
    val remoteNeedsUpload: Boolean,
    val childrenPulled: Int,
    val entriesPulled: Int
)

/**
 * Per-record Last-Write-Wins (LWW) merger with soft-delete tombstones.
 * Ensures concurrent offline logs from two parents merge cleanly inside the single notch.json file.
 */
object SyncMerger {

    fun merge(
        localChildren: List<ChildEntity>,
        localEntries: List<EntryEntity>,
        remoteChildren: List<ChildEntity>,
        remoteEntries: List<EntryEntity>
    ): MergeResult {
        val localChildMap = localChildren.associateBy { it.id }
        val remoteChildMap = remoteChildren.associateBy { it.id }
        val allChildIds = (localChildMap.keys + remoteChildMap.keys).sorted()

        val mergedChildren = mutableListOf<ChildEntity>()
        var localChanged = false
        var remoteNeedsUpload = false
        var childrenPulled = 0

        for (id in allChildIds) {
            val local = localChildMap[id]
            val remote = remoteChildMap[id]
            when {
                local != null && remote == null -> {
                    mergedChildren += local
                    remoteNeedsUpload = true
                }
                local == null && remote != null -> {
                    mergedChildren += remote
                    localChanged = true
                    childrenPulled++
                }
                local != null && remote != null -> {
                    val winner = pickNewerChild(local, remote)
                    mergedChildren += winner
                    if (winner != local) {
                        localChanged = true
                        childrenPulled++
                    }
                    if (winner != remote) {
                        remoteNeedsUpload = true
                    }
                }
            }
        }

        val validChildIds = mergedChildren.map { it.id }.toSet()
        val localEntryMap = localEntries.associateBy { it.id }
        val remoteEntryMap = remoteEntries.associateBy { it.id }
        val allEntryIds = (localEntryMap.keys + remoteEntryMap.keys).sorted()

        val mergedEntries = mutableListOf<EntryEntity>()
        var entriesPulled = 0

        for (id in allEntryIds) {
            val local = localEntryMap[id]
            val remote = remoteEntryMap[id]
            val winner = when {
                local != null && remote == null -> {
                    remoteNeedsUpload = true
                    local
                }
                local == null && remote != null -> {
                    if (remote.childId in validChildIds) {
                        localChanged = true
                        entriesPulled++
                        remote
                    } else {
                        null
                    }
                }
                local != null && remote != null -> {
                    val chosen = pickNewerEntry(local, remote)
                    if (chosen != local) {
                        localChanged = true
                        entriesPulled++
                    }
                    if (chosen != remote) {
                        remoteNeedsUpload = true
                    }
                    chosen
                }
                else -> null
            }
            if (winner != null && winner.childId in validChildIds) {
                mergedEntries += winner
            }
        }

        return MergeResult(
            mergedChildren = mergedChildren,
            mergedEntries = mergedEntries,
            localChanged = localChanged,
            remoteNeedsUpload = remoteNeedsUpload,
            childrenPulled = childrenPulled,
            entriesPulled = entriesPulled
        )
    }

    private fun pickNewerChild(local: ChildEntity, remote: ChildEntity): ChildEntity {
        return when {
            remote.updatedAtEpochMs > local.updatedAtEpochMs -> remote
            local.updatedAtEpochMs > remote.updatedAtEpochMs -> local
            // Deterministic tie-breaker: prefer tombstone if deleted at identical millisecond
            remote.deletedAtEpochMs != null && local.deletedAtEpochMs == null -> remote
            else -> local
        }
    }

    private fun pickNewerEntry(local: EntryEntity, remote: EntryEntity): EntryEntity {
        return when {
            remote.updatedAtEpochMs > local.updatedAtEpochMs -> remote
            local.updatedAtEpochMs > remote.updatedAtEpochMs -> local
            remote.deletedAtEpochMs != null && local.deletedAtEpochMs == null -> remote
            else -> local
        }
    }
}
