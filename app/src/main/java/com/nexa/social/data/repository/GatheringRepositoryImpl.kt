package com.nexa.social.data.repository

import com.nexa.social.core.common.FailureReason
import com.nexa.social.core.common.Ids
import com.nexa.social.core.common.Resource
import com.nexa.social.data.local.GatheringLocalDataSource
import com.nexa.social.data.remote.SupabaseLifeDataSource
import com.nexa.social.domain.model.Gathering
import com.nexa.social.domain.model.SessionState
import com.nexa.social.domain.model.accountUserId
import com.nexa.social.domain.repository.GatheringRepository
import com.nexa.social.domain.repository.UserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class GatheringRepositoryImpl(
    private val local: GatheringLocalDataSource,
    private val userRepository: UserRepository,
    private val sessionFlow: Flow<SessionState>,
    private val remote: SupabaseLifeDataSource? = null
) : GatheringRepository {

    private val lock = Mutex()
    private val _gatherings = MutableStateFlow(
        local.readGatherings().filterNot { remote != null && it.id.startsWith("sample_") }.sortedBy { it.startsAt }
    )
    // Keep other accounts' local-only records on disk while exposing the active account's
    // cloud view. They can be migrated if that account signs in again.
    private var archivedGatherings: List<Gathering> = emptyList()

    override fun observeGatherings(): Flow<List<Gathering>> =
        _gatherings.asStateFlow().map { list -> list.sortedBy { it.startsAt } }

    override fun observeGathering(id: String): Flow<Gathering?> =
        _gatherings.asStateFlow().map { list -> list.firstOrNull { it.id == id } }

    override fun observeUpcoming(): Flow<List<Gathering>> =
        _gatherings.asStateFlow().map { list -> list.filterNot { it.isPast() }.sortedBy { it.startsAt } }

    override suspend fun createGathering(
        title: String, description: String, location: String, isVirtual: Boolean,
        startsAt: Long, durationMinutes: Int, capacity: Int, tags: List<String>
    ): Resource<Gathering> = lock.withLock {
        if (title.trim().length !in 3..120 || description.length > 3000) {
            return@withLock Resource.Failure(FailureReason.REQUIRED)
        }
        if (startsAt <= System.currentTimeMillis()) return@withLock Resource.Failure(FailureReason.OPERATION_NOT_ALLOWED)
        val userId = sessionFlow.first().accountUserId
            ?: return@withLock Resource.Failure(FailureReason.REQUIRES_ACCOUNT)
        val user = userRepository.currentUser.first()
            ?: return@withLock Resource.Failure(FailureReason.GENERIC)
        val gathering = Gathering(
            id = Ids.newId(), title = title.trim(), description = description.trim(),
            hostId = userId, hostName = user.displayName,
            location = location.trim().ifBlank { if (isVirtual) "Nexa Virtual Room" else "Nexa" },
            isVirtual = isVirtual, startsAt = startsAt,
            durationMinutes = durationMinutes.coerceIn(15, 24 * 60),
            capacity = capacity.coerceAtLeast(0), attendeeIds = listOf(userId),
            tags = tags.map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }.distinct().take(5),
            createdAt = System.currentTimeMillis(), isMine = true
        )
        _gatherings.value = (_gatherings.value + gathering).sortedBy { it.startsAt }
        persist()
        // Local-first: the record remains queued in the local file if the network is unavailable.
        remote?.saveGathering(gathering)
        return@withLock Resource.Success(gathering)
    }

    override suspend fun toggleAttendance(id: String): Resource<Gathering> = lock.withLock {
        val userId = sessionFlow.first().accountUserId
            ?: return@withLock Resource.Failure(FailureReason.REQUIRES_ACCOUNT)
        val existing = _gatherings.value.firstOrNull { it.id == id }
            ?: return@withLock Resource.Failure(FailureReason.GENERIC)
        if (existing.isPast()) return@withLock Resource.Failure(FailureReason.OPERATION_NOT_ALLOWED)
        val attending = existing.isAttending(userId)
        if (!attending && existing.isFull()) return@withLock Resource.Failure(FailureReason.GATHERING_FULL)
        val result = remote?.setAttendance(id, !attending, userId)
        if (result is Resource.Failure) {
            if (result.reason == FailureReason.GATHERING_FULL) refreshCloud(userId)
            return@withLock result
        }
        val updated = existing.copy(
            attendeeIds = if (attending) existing.attendeeIds - userId else existing.attendeeIds + userId
        )
        _gatherings.value = _gatherings.value.map { if (it.id == id) updated else it }
        persist()
        return@withLock Resource.Success(updated)
    }

    override suspend fun deleteGathering(id: String): Boolean = lock.withLock {
        val userId = sessionFlow.first().accountUserId ?: return@withLock false
        val existing = _gatherings.value.firstOrNull { it.id == id } ?: return@withLock false
        if (existing.hostId != userId) return@withLock false
        if (remote != null && !remote.deleteGathering(id)) return@withLock false
        _gatherings.value = _gatherings.value.filterNot { it.id == id }
        persist()
        return@withLock true
    }

    override suspend fun refresh(): Boolean = lock.withLock {
        val uid = sessionFlow.first().accountUserId ?: return@withLock false
        refreshCloud(uid)
    }

    private suspend fun refreshCloud(uid: String): Boolean {
        val source = remote ?: return true
        val cloud = source.loadGatherings(uid) ?: return false
        if (sessionFlow.first().accountUserId != uid) return false
        val allLocal = withContext(Dispatchers.IO) { local.readGatherings() }
        val isOwned: (Gathering) -> Boolean = { it.hostId == uid && !it.id.startsWith("sample_") }
        val localOwned = allLocal.filter(isOwned)
        archivedGatherings = allLocal.filterNot(isOwned)
        val cloudIds = cloud.mapTo(mutableSetOf()) { it.id }
        // Cloud attendance is authoritative for records that have already synced.
        val localOnly = localOwned.filterNot { it.id in cloudIds }
        localOnly.forEach { source.saveGathering(it) }
        _gatherings.value = (cloud + localOnly).sortedBy { it.startsAt }
        persist()
        return true
    }

    private suspend fun persist() {
        val snapshot = _gatherings.value
        val durableSnapshot = (snapshot + archivedGatherings).distinctBy { it.id }
        withContext(Dispatchers.IO) { local.writeGatherings(durableSnapshot) }
    }
}
