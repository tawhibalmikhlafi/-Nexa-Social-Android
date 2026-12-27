package com.nexa.social.feature.pulse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.Community
import com.nexa.social.domain.model.UserSummary
import com.nexa.social.domain.model.AccountOrigin
import com.nexa.social.domain.model.WorldPrivacy
import com.nexa.social.domain.repository.CommunityRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

data class PulseTag(
    val name: String,
    val posts: Int,
    val engagement: Int
)

data class PulseCreator(
    val user: UserSummary,
    val posts: Int,
    val engagement: Int
)

data class PulseWorld(
    val id: String,
    val name: String,
    val posts: Int,
    val engagement: Int
)

data class PulseSnapshot(
    val totalPosts: Int = 0,
    val activeToday: Int = 0,
    val tags: List<PulseTag> = emptyList(),
    val creators: List<PulseCreator> = emptyList(),
    val worlds: List<PulseWorld> = emptyList()
)

/**
 * Daily Pulse content and interactions come from Supabase. Tag and creator metrics are derived
 * only from the active challenge's Pulse entries and reactions. World activity is aggregated from
 * world_id/world_name values stored on those same Pulse entry rows.
 */
class PulseViewModel(
    communityRepository: CommunityRepository,
    private val dailyRepository: SupabaseDailyPulseRepository?
) : ViewModel() {

    data class DailyState(
        val loading: Boolean = true,
        val prompt: DailyPulsePrompt? = null,
        val entries: List<DailyPulseEntry> = emptyList(),
        val myEntryId: String? = null,
        val message: String? = null,
        val submitting: Boolean = false,
        val badges: List<PulseBadge> = emptyList(),
        val hasMoreEntries: Boolean = false,
        val loadingMore: Boolean = false,
        val uploadProgress: Float? = null,
        val pendingEntryReactions: Set<String> = emptySet()
    )

    data class FriendsState(
        val loading: Boolean = false,
        val friends: List<PulseFriend> = emptyList(),
        val challenges: List<PulseFriendChallenge> = emptyList(),
        val submitting: Boolean = false,
        val message: String? = null,
        val successMessage: Boolean = false,
        val respondingIds: Set<String> = emptySet()
    )

    data class CommentsState(
        val entryId: String? = null,
        val loading: Boolean = false,
        val comments: List<PulseComment> = emptyList(),
        val submitting: Boolean = false,
        val message: String? = null,
        val hasMore: Boolean = false,
        val loadingMore: Boolean = false,
        val uploadProgress: Float? = null,
        val reactingIds: Set<String> = emptySet(),
        val deletingIds: Set<String> = emptySet()
    )

    private val _dailyState = MutableStateFlow(DailyState())
    val dailyState = _dailyState.asStateFlow()
    private val _commentsState = MutableStateFlow(CommentsState())
    val commentsState = _commentsState.asStateFlow()
    private val _friendsState = MutableStateFlow(FriendsState())
    val friendsState = _friendsState.asStateFlow()
    private val _isOwner = MutableStateFlow(false)
    val isOwner: StateFlow<Boolean> = _isOwner.asStateFlow()
    private val _unreadNoticesCount = MutableStateFlow(0)
    val unreadNoticesCount: StateFlow<Int> = _unreadNoticesCount.asStateFlow()
    private val _activeTagFilter = MutableStateFlow<String?>(null)
    val activeTagFilter: StateFlow<String?> = _activeTagFilter.asStateFlow()
    val availableWorlds: StateFlow<List<Community>> = communityRepository.observeCommunities()
        .map { worlds -> worlds.filter { it.privacy == WorldPrivacy.PUBLIC_LISTED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectTagFilter(tag: String?) {
        _activeTagFilter.update { current ->
            val normalized = tag?.trim()?.removePrefix("#")?.lowercase()?.takeIf { it.isNotBlank() }
            if (current == normalized) null else normalized
        }
    }

    fun clearMessage() {
        _dailyState.update { it.copy(message = null) }
    }

    data class ArchiveState(
        val prompts: List<DailyPulsePrompt> = emptyList(),
        val selected: DailyPulsePrompt? = null,
        val entries: List<DailyPulseEntry> = emptyList(),
        val loading: Boolean = false,
        val failed: Boolean = false,
        val hasMore: Boolean = false
    )

    private val _archiveState = MutableStateFlow(ArchiveState())
    val archiveState = _archiveState.asStateFlow()
    private var archiveGeneration = 0

    fun loadArchive(more: Boolean = false) {
        val previous = _archiveState.value
        if (more && (previous.loading || !previous.hasMore || previous.selected != null)) return
        val generation = ++archiveGeneration
        val existing = if (more) previous.prompts else emptyList()
        _archiveState.value = ArchiveState(prompts = existing, loading = true)
        viewModelScope.launch {
            val page = dailyRepository?.loadArchive(pageOffset = existing.size)
            if (generation != archiveGeneration) return@launch
            _archiveState.value = ArchiveState(
                prompts = (existing + page.orEmpty()).distinctBy { it.id },
                failed = page == null,
                hasMore = page?.size == 40
            )
        }
    }

    fun openArchivedPrompt(prompt: DailyPulsePrompt, more: Boolean = false) {
        val previous = _archiveState.value
        if (more && (previous.loading || !previous.hasMore || previous.selected?.id != prompt.id)) return
        val generation = ++archiveGeneration
        val existing = if (more) previous.entries else emptyList()
        _archiveState.update { it.copy(selected = prompt, entries = existing, loading = true, failed = false, hasMore = false) }
        viewModelScope.launch {
            val page = dailyRepository?.load(pageOffset = existing.size, archivedPromptId = prompt.id)
            if (generation != archiveGeneration) return@launch
            _archiveState.update { it.copy(
                entries = (existing + page?.entries.orEmpty()).distinctBy { entry -> entry.id },
                loading = false, failed = page?.prompt == null, hasMore = page?.hasMoreEntries == true
            ) }
        }
    }

    internal val leagueRepository: SupabaseDailyPulseRepository? get() = dailyRepository

    private var dailyGeneration = 0
    private var commentsGeneration = 0
    init {
        refreshDaily()
        refreshMeta()
    }

    fun refreshMeta() {
        viewModelScope.launch {
            val repo = dailyRepository ?: return@launch
            _isOwner.value = runCatching {
                repo.pulseModuleRpc("nexa_is_owner")?.asBoolean == true
            }.getOrDefault(false)
            val notices = repo.pulseModuleRows("notices").orEmpty()
            _unreadNoticesCount.value = notices.count { row ->
                runCatching {
                    val v = row.get("read_at")
                    v == null || v.isJsonNull || v.asString.isBlank()
                }.getOrDefault(false)
            }
        }
    }

    fun refreshDailyIfIdle() {
        val state = _dailyState.value
        val challengeExpired = state.prompt?.endsAt?.let {
            runCatching { Instant.parse(it).isBefore(Instant.now()) }.getOrDefault(false)
        } ?: false
        if (!state.loading && !state.loadingMore && !state.submitting &&
            (state.entries.size <= 40 || challengeExpired)
        ) {
            refreshDaily()
        }
    }

    fun refreshDaily() {
        val generation = ++dailyGeneration
        viewModelScope.launch {
            _dailyState.update { it.copy(loading = true, message = null, loadingMore = false) }
            val feed = dailyRepository?.load()
            val earnedBadges = dailyRepository?.loadMyBadges().orEmpty().associateBy { it.id }
            if (generation != dailyGeneration) return@launch
            val badges = PulseBadge.catalog.map { it.copy(earnedAt = earnedBadges[it.id]?.earnedAt) }
            _dailyState.value = if (feed == null) {
                _dailyState.value.copy(loading = false,
                    message = "تعذر الاتصال بنبض Nexa. اضغط إعادة المحاولة بعد التحقق من الإنترنت.",
                    submitting = false, uploadProgress = null, badges = badges)
            } else {
                DailyState(
                    loading = false, prompt = feed.prompt, entries = feed.entries,
                    myEntryId = feed.myEntryId, badges = badges,
                    hasMoreEntries = feed.hasMoreEntries
                )
            }
            feed?.prompt?.id?.let(::refreshFriends)
        }
    }

    fun loadMoreEntries() {
        val state = _dailyState.value
        val currentPromptId = state.prompt?.id ?: return
        if (state.loading || state.loadingMore || !state.hasMoreEntries) return
        val generation = dailyGeneration
        val offset = state.entries.size
        viewModelScope.launch {
            _dailyState.update { it.copy(loadingMore = true, message = null) }
            val page = dailyRepository?.load(pageOffset = offset)
            if (generation != dailyGeneration || _dailyState.value.prompt?.id != currentPromptId) return@launch
            _dailyState.update { current ->
                if (page == null) current.copy(
                    loadingMore = false, message = "تعذر تحميل المزيد من المشاركات، أعد المحاولة."
                )
                else if (page.prompt?.id != currentPromptId || current.entries.size != offset)
                    current.copy(loadingMore = false)
                else current.copy(
                    entries = (current.entries + page.entries).distinctBy { it.id },
                    hasMoreEntries = page.hasMoreEntries,
                    loadingMore = false,
                    myEntryId = current.myEntryId ?: page.myEntryId
                )
            }
        }
    }

    fun refreshFriends(promptId: String) {
        viewModelScope.launch {
            _friendsState.update { it.copy(loading = true, message = if (it.successMessage) it.message else null) }
            val friends = dailyRepository?.loadMutualFriends()
            val challenges = dailyRepository?.loadFriendChallenges(promptId)
            if (_dailyState.value.prompt?.id != promptId) return@launch
            _friendsState.update { current ->
                if (friends == null || challenges == null)
                    current.copy(loading = false, message = "تعذر تحميل الأصدقاء والتحديات. تحقق من الاتصال.",
                        successMessage = false)
                else current.copy(loading = false, friends = friends, challenges = challenges,
                    message = null)
            }
        }
    }

    fun sendFriendChallenge(friendId: String, message: String = "", onResult: (Boolean) -> Unit = {}) {
        val promptId = _dailyState.value.prompt?.id ?: return
        if (_friendsState.value.submitting) return
        _friendsState.update { it.copy(submitting = true, message = null) }
        viewModelScope.launch {
            val ok = dailyRepository?.sendFriendChallenge(promptId, friendId, message) == true
            onResult(ok)
            _friendsState.update {
                it.copy(submitting = false, successMessage = ok,
                    message = if (ok) "تم إرسال التحدي أو يوجد طلب معلّق بالفعل." else "تعذر إرسال التحدي. تحقق من اتصالك وأهلية الصديق وأن التحدي ما زال مفتوحًا.")
            }
            if (ok) refreshFriends(promptId)
        }
    }

    fun respondToFriendChallenge(challengeId: String, accepted: Boolean) {
        val promptId = _dailyState.value.prompt?.id ?: return
        if (challengeId in _friendsState.value.respondingIds) return
        _friendsState.update { it.copy(respondingIds = it.respondingIds + challengeId) }
        viewModelScope.launch {
            val ok = dailyRepository?.respondToFriendChallenge(challengeId, accepted) == true
            _friendsState.update {
                it.copy(respondingIds = it.respondingIds - challengeId, successMessage = ok,
                    message = if (ok) "تم تحديث حالة التحدي." else "تعذر تحديث التحدي. أعد المحاولة.")
            }
            if (ok) refreshFriends(promptId)
        }
    }

    fun publish(
        text: String,
        imageUri: String? = null,
        videoUri: String? = null,
        worldId: String? = null,
        worldName: String? = null,
        onResult: (Boolean) -> Unit = {}
    ) {
        val prompt = _dailyState.value.prompt ?: return
        if (_dailyState.value.submitting || !PulseInputRules.validEntry(text, imageUri, videoUri)) return
        viewModelScope.launch {
            _dailyState.update { it.copy(submitting = true, uploadProgress = null, message = null) }
            val progress: (Float) -> Unit = { fraction ->
                _dailyState.update { if (it.submitting) it.copy(uploadProgress = fraction.coerceIn(0f, 1f)) else it }
            }
            // Content providers and media metadata can perform blocking I/O.
            val ok = withContext(Dispatchers.IO) {
                dailyRepository?.publish(
                    prompt.id, text, imageUri, videoUri, worldId, worldName,
                    onUploadProgress = progress
                ) == true
            }
            onResult(ok)
            if (ok) refreshDaily()
            else _dailyState.update {
                it.copy(submitting = false, uploadProgress = null,
                    message = "لم تُنشر المشاركة. تحقق من نوع الملف وحجمه والاتصال، أو ربما شاركت بالفعل.")
            }
        }
    }

    fun loadComments(entryId: String) {
        val generation = ++commentsGeneration
        viewModelScope.launch {
            val retained = _commentsState.value.takeIf { it.entryId == entryId }?.comments.orEmpty()
            _commentsState.value = CommentsState(entryId = entryId, loading = true, comments = retained)
            val page = dailyRepository?.loadComments(entryId)
            if (generation != commentsGeneration || _commentsState.value.entryId != entryId) return@launch
            _commentsState.value = if (page == null) {
                _commentsState.value.copy(loading = false,
                    message = "تعذر تحميل التعليقات. تحقق من الاتصال ثم أعد المحاولة.")
            } else CommentsState(entryId = entryId, comments = page.comments, hasMore = page.hasMore)
        }
    }

    fun loadMoreComments(entryId: String) {
        val state = _commentsState.value
        if (state.entryId != entryId || state.loading || state.loadingMore || !state.hasMore) return
        val generation = commentsGeneration
        val offset = state.comments.size
        viewModelScope.launch {
            _commentsState.update { it.copy(loadingMore = true, message = null) }
            val page = dailyRepository?.loadComments(entryId, pageOffset = offset)
            if (generation != commentsGeneration || _commentsState.value.entryId != entryId) return@launch
            _commentsState.update { current ->
                if (page == null) current.copy(loadingMore = false,
                    message = "تعذر تحميل التعليقات القديمة. أعد المحاولة.")
                else if (current.comments.size != offset) current.copy(loadingMore = false)
                else current.copy(
                    loadingMore = false, comments = (current.comments + page.comments).distinctBy { it.id },
                    hasMore = page.hasMore
                )
            }
        }
    }

    fun addComment(
        entryId: String, text: String, imageUri: String? = null,
        videoUri: String? = null, parentId: String? = null,
        onResult: (Boolean) -> Unit = {}
    ) {
        val clean = text.trim()
        if (!PulseInputRules.validComment(clean, imageUri, videoUri)
            || _commentsState.value.submitting || _commentsState.value.entryId != entryId) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            _commentsState.update { it.copy(submitting = true, uploadProgress = null, message = null) }
            val progress: (Float) -> Unit = { fraction ->
                _commentsState.update { state ->
                    if (state.entryId == entryId && state.submitting)
                        state.copy(uploadProgress = fraction.coerceIn(0f, 1f))
                    else state
                }
            }
            val ok = dailyRepository?.addComment(
                entryId, clean, imageUri, videoUri, parentId, onUploadProgress = progress
            ) == true
            onResult(ok)
            if (_commentsState.value.entryId != entryId) return@launch
            _commentsState.update {
                it.copy(submitting = false, uploadProgress = null,
                    message = if (ok) null else "تعذر نشر التعليق. قد يكون التحدي انتهى أو انقطع الاتصال.")
            }
            if (ok) {
                _dailyState.update { current ->
                    current.copy(
                        entries = current.entries.map {
                            if (it.id == entryId) it.copy(commentCount = it.commentCount + 1) else it
                        }
                    )
                }
                loadComments(entryId)
            }
        }
    }

    fun reactToComment(commentId: String, emoji: String) {
        val state = _commentsState.value
        val comment = state.comments.firstOrNull { it.id == commentId } ?: return
        val activeEntryId = state.entryId
        if (commentId in state.reactingIds || emoji.isBlank()) return
        _commentsState.update { it.copy(reactingIds = it.reactingIds + commentId) }
        viewModelScope.launch {
            val ok = dailyRepository?.toggleCommentReaction(commentId, emoji, comment.myReaction) == true
            _commentsState.update { current ->
                if (current.entryId != activeEntryId) current
                else if (!ok) current.copy(reactingIds = current.reactingIds - commentId,
                    message = "تعذر حفظ التفاعل. أعد المحاولة.")
                else current.copy(reactingIds = current.reactingIds - commentId,
                    comments = current.comments.map { existing ->
                        if (existing.id != commentId) existing else {
                            val removed = comment.myReaction == emoji
                            existing.copy(
                                myReaction = if (removed) null else emoji,
                                reactionCount = (existing.reactionCount + when {
                                    removed -> -1
                                    comment.myReaction == null -> 1
                                    else -> 0
                                }).coerceAtLeast(0)
                            )
                        }
                    })
            }
        }
    }

    fun deleteComment(commentId: String) {
        val state = _commentsState.value
        val activeEntryId = state.entryId
        if (state.comments.none { it.id == commentId && it.isMine }
            || commentId in state.deletingIds) return
        _commentsState.update { it.copy(deletingIds = it.deletingIds + commentId) }
        viewModelScope.launch {
            val ok = dailyRepository?.deleteComment(commentId) == true
            _commentsState.update { current ->
                if (current.entryId != activeEntryId) current
                else if (ok) current.copy(
                    deletingIds = current.deletingIds - commentId,
                    comments = current.comments.filterNot { it.id == commentId }, message = null
                ) else current.copy(
                    deletingIds = current.deletingIds - commentId,
                    message = "تعذر حذف التعليق. تحقق من الاتصال."
                )
            }
            if (ok && activeEntryId != null) {
                _dailyState.update { current ->
                    current.copy(
                        entries = current.entries.map {
                            if (it.id == activeEntryId) it.copy(commentCount = (it.commentCount - 1).coerceAtLeast(0)) else it
                        }
                    )
                }
            }
        }
    }

    fun toggleReaction(entry: DailyPulseEntry) {
        if (entry.id in _dailyState.value.pendingEntryReactions) return
        val wasLiked = entry.likedByMe
        val delta = if (wasLiked) -1 else 1
        // Optimistic update for snappy feedback; rolls back cleanly on failure.
        _dailyState.update { current ->
            current.copy(
                pendingEntryReactions = current.pendingEntryReactions + entry.id,
                entries = current.entries.map {
                    if (it.id != entry.id) it else it.copy(
                        likedByMe = !wasLiked,
                        reactions = (it.reactions + delta).coerceAtLeast(0)
                    )
                }
            )
        }
        viewModelScope.launch {
            val ok = dailyRepository?.setReaction(entry.id, !wasLiked) == true
            _dailyState.update { current ->
                if (ok) current.copy(pendingEntryReactions = current.pendingEntryReactions - entry.id)
                else current.copy(
                    pendingEntryReactions = current.pendingEntryReactions - entry.id,
                    message = "تعذر تسجيل الإعجاب. تم التراجع.",
                    entries = current.entries.map {
                        if (it.id != entry.id) it else it.copy(
                            likedByMe = wasLiked,
                            reactions = (it.reactions - delta).coerceAtLeast(0)
                        )
                    }
                )
            }
        }
    }

    fun deleteMyEntry() {
        val id = _dailyState.value.myEntryId ?: return
        if (_dailyState.value.submitting) return
        viewModelScope.launch {
            _dailyState.update { it.copy(submitting = true) }
            val ok = dailyRepository?.deleteEntry(id) == true
            if (ok) refreshDaily()
            else _dailyState.update {
                it.copy(submitting = false, message = "تعذر حذف المشاركة. حاول مجددًا.")
            }
        }
    }

    val snapshot: StateFlow<PulseSnapshot> = dailyState
        .map { state -> computePulseStats(state.entries) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PulseSnapshot())

    /**
     * Pulse analytics are computed only from rows returned by pulse_entries and
     * pulse_reactions. World activity uses world_id/world_name stored on those same entry rows.
     */
    private fun computePulseStats(entries: List<DailyPulseEntry>): PulseSnapshot {
        val startOfDay = LocalDate.now(ZoneOffset.UTC)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val tagScores = mutableMapOf<String, Pair<Int, Int>>()
        entries.forEach { entry ->
            hashtagsOf(entry.body).distinct().forEach { raw ->
                val tag = raw.trim().lowercase()
                if (tag.isNotBlank()) {
                    val current = tagScores[tag] ?: (0 to 0)
                    tagScores[tag] = (current.first + 1) to (current.second + entry.reactions)
                }
            }
        }

        val creators = entries.groupBy { it.userId }.map { (userId, authored) ->
            val first = authored.first()
            PulseCreator(
                user = UserSummary(
                    id = userId,
                    username = first.username,
                    displayName = first.displayName,
                    avatarUri = first.avatarUrl,
                    accountOrigin = AccountOrigin.REMOTE_ACCOUNT
                ),
                posts = authored.size,
                engagement = authored.sumOf { it.reactions }
            )
        }.sortedWith(
            compareByDescending<PulseCreator> { it.engagement }
                .thenByDescending { it.posts }
        ).take(5)

        val worlds = entries.mapNotNull { entry ->
            val id = entry.worldId ?: return@mapNotNull null
            val name = entry.worldName ?: return@mapNotNull null
            id to (name to entry.reactions)
        }.groupBy({ it.first }, { it.second })
            .map { (id, values) ->
                PulseWorld(
                    id = id,
                    name = values.first().first,
                    posts = values.size,
                    engagement = values.sumOf { it.second }
                )
            }
            .sortedWith(compareByDescending<PulseWorld> { it.engagement }.thenByDescending { it.posts })
            .take(5)

        return PulseSnapshot(
            totalPosts = entries.size,
            activeToday = entries.count { entry ->
                runCatching { Instant.parse(entry.createdAt).toEpochMilli() >= startOfDay }.getOrDefault(false)
            },
            tags = tagScores.map { (name, score) -> PulseTag(name, score.first, score.second) }
                .sortedWith(compareByDescending<PulseTag> { it.engagement }.thenByDescending { it.posts })
                .take(12),
            creators = creators,
            worlds = worlds
        )
    }

    private fun hashtagsOf(text: String): List<String> =
        Regex("#([\\p{L}\\p{N}_]{2,30})")
            .findAll(text)
            .map { it.groupValues[1] }
            .toList()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = nexaApplication().container
                PulseViewModel(
                    communityRepository = container.communityRepository,
                    dailyRepository = container.dailyPulseRepository
                )
            }
        }
    }
}
