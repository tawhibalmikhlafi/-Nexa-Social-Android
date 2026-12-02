package com.nexa.social.data.repository

import com.nexa.social.data.local.WellbeingCache
import com.nexa.social.data.local.WellbeingLocalDataSource
import com.nexa.social.data.remote.SupabaseLifeDataSource
import com.nexa.social.domain.model.SessionState
import com.nexa.social.domain.model.WellbeingPlan
import com.nexa.social.domain.model.accountUserId
import com.nexa.social.domain.repository.WellbeingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class WellbeingRepositoryImpl(
    private val local: WellbeingLocalDataSource,
    session: Flow<SessionState>,
    private val remote: SupabaseLifeDataSource? = null
) : WellbeingRepository {
    private val account = session.map { it.accountUserId }.distinctUntilChanged()
    private val changes = MutableStateFlow(0L)
    private val lock = Mutex()

    override val plan: Flow<WellbeingPlan> = account.combine(changes) { userId, _ ->
        local.read(userId)?.plan ?: visibleLegacy(userId) ?: WellbeingPlan()
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    override suspend fun update(transform: (WellbeingPlan) -> WellbeingPlan) = withContext(Dispatchers.IO) {
        val userId = account.first()
        lock.withLock {
            val cached = local.read(userId)
            val previous = cached?.plan ?: visibleLegacy(userId)
                ?: userId?.let { remote?.loadWellbeing(it)?.getOrNull()?.let(::sanitize) }
                ?: WellbeingPlan()
            val next = sanitize(transform(previous))
            if (previous == next) return@withLock
            val needsSync = remote != null && userId != null
            val entry = WellbeingCache(next, pendingSync = needsSync)
            store(userId, entry)
            if (userId != null && remote?.saveWellbeing(next, userId) == true) {
                store(userId, entry.copy(pendingSync = false))
            }
        }
    }

    override suspend fun refresh() = withContext(Dispatchers.IO) {
        val source = remote ?: return@withContext
        val userId = account.first() ?: return@withContext
        lock.withLock {
            if (source.currentUserId() != userId) return@withLock
            val cached = local.read(userId)
            if (cached?.pendingSync == true) {
                if (source.saveWellbeing(cached.plan, userId)) store(userId, cached.copy(pendingSync = false))
                return@withLock
            }
            val cloud = source.loadWellbeing(userId).getOrElse { return@withLock }
            if (cloud != null) {
                store(userId, WellbeingCache(sanitize(cloud), pendingSync = false))
            } else {
                val legacy = local.readLegacy(userId, allowUnowned = true)?.let(::sanitize) ?: return@withLock
                local.claimLegacy(userId)
                store(userId, WellbeingCache(legacy, pendingSync = !source.saveWellbeing(legacy, userId)))
            }
        }
    }

    // Unclaimed legacy data is shown locally and is claimed by a signed-in account only after
    // a successful cloud lookup confirms that the account has no saved plan.
    private fun visibleLegacy(userId: String?): WellbeingPlan? =
        local.readLegacy(userId, allowUnowned = remote == null)?.let(::sanitize)

    private fun store(userId: String?, entry: WellbeingCache) {
        local.write(userId, entry)
        changes.value += 1
    }

    private fun sanitize(plan: WellbeingPlan) = plan.copy(
        dailyIntention = plan.dailyIntention.take(500),
        quietStartHour = plan.quietStartHour.coerceIn(0, 23),
        quietEndHour = plan.quietEndHour.coerceIn(0, 23),
        dailyGoalMinutes = plan.dailyGoalMinutes.coerceIn(5, 1440)
    )
}
