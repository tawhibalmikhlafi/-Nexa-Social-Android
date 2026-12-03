package com.nexa.social.data.repository

import com.nexa.social.core.common.FailureReason
import com.nexa.social.core.common.Ids
import com.nexa.social.core.common.Resource
import com.nexa.social.data.remote.SupabaseWorldDataSource
import com.nexa.social.data.remote.SupabaseWorldRealtime
import com.nexa.social.data.media.MediaStorage
import com.nexa.social.data.media.MediaBucket
import com.nexa.social.data.local.CommunityLocalDataSource
import com.nexa.social.data.local.CommunityMembershipState
import com.nexa.social.data.local.PendingWorldPost
import com.nexa.social.domain.model.Community
import com.nexa.social.domain.model.CommunityCategory
import com.nexa.social.domain.model.CommunityMember
import com.nexa.social.domain.model.CommunityPost
import com.nexa.social.domain.model.CommunityRole
import com.nexa.social.domain.model.AccountOrigin
import com.nexa.social.domain.model.WorldComment
import com.nexa.social.domain.model.WorldJoinRequest
import com.nexa.social.domain.model.WorldInvitation
import com.nexa.social.domain.model.WorldReport
import com.nexa.social.domain.model.CounterKind
import com.nexa.social.domain.model.GuestIdentity
import com.nexa.social.domain.model.SessionState
import com.nexa.social.domain.model.UserSummary
import com.nexa.social.domain.model.WorldPrivacy
import com.nexa.social.domain.repository.AchievementRepository
import com.nexa.social.domain.repository.CommunityRepository
import com.nexa.social.domain.repository.UserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CommunityRepositoryImpl(
    private val local: CommunityLocalDataSource,
    private val userRepository: UserRepository,
    private val sessionFlow: Flow<SessionState>,
    private val achievements: AchievementRepository,
    private val remoteWorlds: SupabaseWorldDataSource? = null,
    private val mediaStorage: MediaStorage? = null,
    private val realtime: SupabaseWorldRealtime? = null
) : CommunityRepository {

    override fun worldChanges(): Flow<String> = realtime?.changes() ?: kotlinx.coroutines.flow.emptyFlow()

    private val _serverWorlds = MutableStateFlow<List<Community>>(emptyList())
    private var activeUserId: String? = null
    private val _posts = MutableStateFlow<List<CommunityPost>>(emptyList())
    private val pendingWorldPosts = MutableStateFlow(local.readWorldPostOutbox())
    private val postOutboxMutex = Mutex()

    private fun PendingWorldPost.toDisplayPost(): CommunityPost = CommunityPost(
        id = id, communityId = worldId,
        author = UserSummary(userId, userId.take(8), authorName, null, AccountOrigin.REMOTE_ACCOUNT),
        text = text, imageUri = null, createdAt = createdAt,
        likeCount = 0, commentCount = 0, likedByMe = false, isLocal = true
    )

    private suspend fun retryPendingWorldPosts(userId: String) {
        val store = remoteWorlds ?: return
        postOutboxMutex.withLock {
            for (queued in pendingWorldPosts.value.filter { it.userId == userId }) {
                val sentId = runCatching {
                    store.createPost(queued.worldId, queued.text, postId = queued.id)
                }.getOrNull() ?: continue
                val remaining = pendingWorldPosts.value.filterNot { it.id == queued.id }
                withContext(Dispatchers.IO) { local.writeWorldPostOutbox(remaining) }
                pendingWorldPosts.value = remaining
                _posts.value = _posts.value.filterNot { it.id == queued.id } +
                    queued.toDisplayPost().copy(isLocal = false)
            }
        }
    }
    private var worldPageOffset = 0
    private var hasMoreWorlds = true
    private val postOffsets = mutableMapOf<String,Int>()
    private val postEnd = mutableSetOf<String>()
    private val _members = MutableStateFlow<Map<String, List<CommunityMember>>>(emptyMap())

    private fun allCommunities(): List<Community> {
        return _serverWorlds.value
    }

    override fun observeCommunities(): Flow<List<Community>> =
        combineFlows { allCommunities() }.onStart { refresh() }

    override fun observeJoinedCommunities(): Flow<List<Community>> =
        combineFlows { allCommunities().filter { it.isJoinedLocally } }.onStart { refresh() }

    override fun observeCommunity(id: String): Flow<Community?> =
        combineFlows { allCommunities().firstOrNull { it.id == id } }.onStart { refresh() }

    private fun <T> combineFlows(transform: () -> T): Flow<T> =
        _serverWorlds.asStateFlow().map { transform() }

    override suspend fun refresh() {
        val userId = remoteWorlds?.currentUserId()
        if (userId != activeUserId) {
            activeUserId = userId
            _serverWorlds.value = emptyList()
            _posts.value = emptyList()
            _members.value = emptyMap()
            worldPageOffset = 0
            hasMoreWorlds = true
            postOffsets.clear()
            postEnd.clear()
        }
        if (userId == null) return
        remoteWorlds?.list(offset = 0, limit = 40)?.let { fresh ->
            // Preserve previously paged worlds while replacing fresh metadata.
            val ids = fresh.mapTo(HashSet()) { it.id }
            val tail = _serverWorlds.value.filterNot { it.id in ids }
            _serverWorlds.value = (fresh + tail).sortedByDescending { it.createdAt }
            worldPageOffset = maxOf(worldPageOffset, fresh.size)
            if (fresh.size < 40) hasMoreWorlds = false
        }
        retryPendingWorldPosts(userId)
    }

    override suspend fun loadMoreWorlds(): Int {
        if (!hasMoreWorlds || activeUserId == null) return 0
        val offset = worldPageOffset
        val page = remoteWorlds?.list(offset = offset, limit = 40) ?: return -1
        worldPageOffset += page.size
        if (page.size < 40) hasMoreWorlds = false
        val ids = _serverWorlds.value.mapTo(HashSet()) { it.id }
        val incoming = page.filterNot { it.id in ids }
        _serverWorlds.value = (_serverWorlds.value + incoming).sortedByDescending { it.createdAt }
        return incoming.size
    }

    override suspend fun fetchWorld(communityId: String): Community? {
        val found = remoteWorlds?.getWorld(communityId) ?: return null
        _serverWorlds.value = listOf(found) + _serverWorlds.value.filterNot { it.id == found.id }
        return found
    }

    override suspend fun loadOlderWorldPosts(communityId: String): Int {
        if (communityId in postEnd || activeUserId == null) return 0
        val offset = postOffsets[communityId] ?: 0
        val older = remoteWorlds?.posts(communityId, offset, 40) ?: return -1
        postOffsets[communityId] = offset + older.size
        if (older.size < 40) postEnd += communityId
        val ids = _posts.value.mapTo(HashSet()) { it.id }
        _posts.value = _posts.value + older.filterNot { it.id in ids }
        return older.size
    }

    override suspend fun refreshCommunityPosts(communityId: String) = refreshPosts(communityId)

    private suspend fun refreshPosts(worldId: String) {
        refresh()
        if (activeUserId == null) return
        remoteWorlds?.posts(worldId, limit = 40)?.let { incoming ->
            val newIds = incoming.mapTo(HashSet()) { it.id }
            _posts.value = _posts.value.filterNot { it.communityId == worldId || it.id in newIds } +
                incoming + _posts.value.filter { it.communityId == worldId && it.id !in newIds }
            postOffsets[worldId] = maxOf(postOffsets[worldId] ?: 0, incoming.size)
            if (incoming.size < 40) postEnd += worldId
        }
    }

    override suspend fun toggleMembership(id: String) {
        val serverWorld = _serverWorlds.value.firstOrNull { it.id == id }
        if (serverWorld != null) {
            if (serverWorld.createdByMe) return
            val joined = !serverWorld.isJoinedLocally
            if (joined && serverWorld.privacy == WorldPrivacy.PRIVATE) {
                remoteWorlds?.requestMembership(id)
                return
            }
            if (remoteWorlds?.setMembership(id, joined) == true) {
                _serverWorlds.value = _serverWorlds.value.map {
                    if (it.id == id) it.copy(isJoinedLocally = joined) else it
                }
                refreshCommunityMembers(id)
                refresh()
            }
            return
        }
    }

    override fun observeCommunityMembers(communityId: String): Flow<List<CommunityMember>> =
        _members.asStateFlow().map { it[communityId].orEmpty() }.onStart { refreshCommunityMembers(communityId) }

    override suspend fun refreshCommunityMembers(communityId: String) {
        refresh()
        if (activeUserId == null) return
        remoteWorlds?.members(communityId)?.let { members ->
            _members.value = _members.value + (communityId to members)
        }
        remoteWorlds?.events(communityId)?.let { events ->
            _serverWorlds.value = _serverWorlds.value.map {
                if (it.id == communityId) it.copy(events = events) else it
            }
        }
    }

    override fun observeCommunityPosts(communityId: String): Flow<List<CommunityPost>> = kotlinx.coroutines.flow.flow {
        refreshPosts(communityId)
        emitAll(combine(_posts.asStateFlow(), pendingWorldPosts.asStateFlow()) { posts, queued ->
            val localPending = queued.filter { it.worldId == communityId && it.userId == activeUserId }
                .map { it.toDisplayPost() }
            (posts.filter { it.communityId == communityId } + localPending)
                .distinctBy { it.id }
                .sortedWith(compareByDescending<CommunityPost> { it.pinned }.thenByDescending { it.createdAt })
        })
    }

    override suspend fun createCommunityPost(
        communityId: String,
        text: String,
        imageUris: List<String>
    ): CommunityPost {
        if (remoteWorlds != null) {
            if (text.isBlank()) throw IllegalStateException("Post text is required")
            val world = _serverWorlds.value.firstOrNull { it.id == communityId }
                ?: throw IllegalStateException("World not found")
            if (imageUris.size > 1) throw IllegalStateException("Only one image is supported")
            if (imageUris.isNotEmpty() && world.privacy != WorldPrivacy.PUBLIC_LISTED)
                throw IllegalStateException("Images require a public world")
            var uploadedPath: String? = null
            val uploadedUrl = if (imageUris.isNotEmpty()) {
                val storage = mediaStorage ?: throw IllegalStateException("Storage unavailable")
                val owner = remoteWorlds.currentUserId() ?: throw IllegalStateException("Sign in required")
                val path = owner + "/" + java.util.UUID.randomUUID() + ".jpg"
                uploadedPath = path
                when (val result = storage.uploadImage(imageUris.first(), MediaBucket.WORLDS, path)) {
                    is Resource.Success -> result.data
                    else -> throw IllegalStateException("Image upload failed")
                }
            } else null
            val stableId = Ids.newId()
            val postId = remoteWorlds.createPost(communityId, text, uploadedUrl, postId = stableId)
            if (postId == null) {
                uploadedPath?.let { path -> runCatching { mediaStorage?.deleteObject(MediaBucket.WORLDS, path) } }
                if (imageUris.isEmpty()) {
                    val viewer = userRepository.currentUser.first()
                    val pending = PendingWorldPost(
                        id = stableId, worldId = communityId,
                        userId = remoteWorlds.currentUserId() ?: throw IllegalStateException("Sign in required"),
                        authorName = viewer?.displayName.orEmpty(),
                        text = text.trim(), createdAt = System.currentTimeMillis()
                    )
                    postOutboxMutex.withLock {
                        val next = pendingWorldPosts.value + pending
                        withContext(Dispatchers.IO) { local.writeWorldPostOutbox(next) }
                        pendingWorldPosts.value = next
                    }
                    return pending.toDisplayPost()
                }
                throw IllegalStateException("World post could not be saved to server")
            }
            refreshPosts(communityId)
            return _posts.value.firstOrNull { it.id == postId }
                ?: throw IllegalStateException("World post was not returned by server")
        }
        throw IllegalStateException("World server is not configured")
    }

    override suspend fun deleteCommunityPost(postId: String): Boolean {
        val queued = pendingWorldPosts.value.firstOrNull { it.id == postId && it.userId == activeUserId }
        if (queued != null) {
            postOutboxMutex.withLock {
                val remaining = pendingWorldPosts.value.filterNot { it.id == postId }
                withContext(Dispatchers.IO) { local.writeWorldPostOutbox(remaining) }
                pendingWorldPosts.value = remaining
            }
            return true
        }
        val existing = _posts.value.firstOrNull { it.id == postId }
        if (remoteWorlds != null) {
            if (!remoteWorlds.deletePost(postId)) return false
            _posts.value = _posts.value.filterNot { it.id == postId }
            val previousImage = existing?.imageUri
            if (existing?.author?.id == remoteWorlds.currentUserId() &&
                previousImage?.contains("/storage/v1/object/public/world-media/") == true) {
                runCatching { mediaStorage?.deleteByPublicUrl(previousImage) }
            }
            return true
        }
        return false
    }

    override suspend fun toggleCommunityPostLike(communityId: String, postId: String, reaction: String?) {
        if (remoteWorlds != null) {
            val current = _posts.value.firstOrNull { it.id == postId }?.myReaction
            val next = if (reaction != null && reaction != current) reaction else if (reaction == current) null else if (current == null) "👍" else null
            if (remoteWorlds.react(postId, next)) refreshPosts(communityId)
            return
        }
    }

    override suspend fun createCommunity(
        name: String,
        description: String,
        category: CommunityCategory,
        privacy: WorldPrivacy,
        rules: List<String>
    ): Resource<Community> {
        if (name.trim().length < 3) return Resource.Failure(FailureReason.REQUIRED)
        val session = sessionFlow.first()
        if (session !is SessionState.LocalAccount && session !is SessionState.RemoteAccount) {
            return Resource.Failure(FailureReason.REQUIRES_ACCOUNT)
        }
        if (session !is SessionState.RemoteAccount || remoteWorlds == null) {
            return Resource.Failure(FailureReason.NOT_CONFIGURED)
        }
        return when (val result = remoteWorlds.create(name, description, category, privacy, rules)) {
            is Resource.Success -> {
                _serverWorlds.value = (listOf(result.data) + _serverWorlds.value).distinctBy { it.id }
                result
            }
            is Resource.Failure -> result
            Resource.Loading -> Resource.Failure(FailureReason.GENERIC)
        }
    }

    override suspend fun updateCommunity(
        id: String,
        name: String,
        description: String,
        category: CommunityCategory,
        privacy: WorldPrivacy,
        rules: List<String>
    ): Community? {
        val serverWorld = _serverWorlds.value.firstOrNull { it.id == id }
        if (serverWorld != null) {
            if (!serverWorld.createdByMe || remoteWorlds?.update(id, name, description, category, privacy, rules) != true) return null
            if (privacy == WorldPrivacy.PRIVATE && serverWorld.coverUri != null) {
                runCatching { mediaStorage?.deleteByPublicUrl(serverWorld.coverUri) }
            }
            val updated = serverWorld.copy(name = name.trim(), description = description.trim(), category = category,
                coverUri = if (privacy == WorldPrivacy.PRIVATE) null else serverWorld.coverUri,
                privacy = privacy, rules = rules.map { it.trim() }.filter { it.isNotBlank() })
            _serverWorlds.value = _serverWorlds.value.map { if (it.id == id) updated else it }
            return updated
        }
        return null
    }

    override suspend fun removeWorldCover(id: String): Boolean {
        val world = _serverWorlds.value.firstOrNull { it.id == id } ?: return false
        if (!world.createdByMe) return false
        if (remoteWorlds?.clearCover(id) != true) return false
        world.coverUri?.let { old ->
            runCatching { mediaStorage?.deleteByPublicUrl(old) }
        }
        _serverWorlds.value = _serverWorlds.value.map {
            if (it.id == id) it.copy(coverUri = null) else it
        }
        return true
    }

    override suspend fun updateWorldCover(id: String, imageUri: String): Boolean {
        val world = _serverWorlds.value.firstOrNull { it.id == id } ?: return false
        if (!world.createdByMe || world.privacy == WorldPrivacy.PRIVATE) return false
        val store = remoteWorlds ?: return false
        val storage = mediaStorage ?: return false
        val owner = store.currentUserId() ?: return false
        val path = "$owner/covers/${java.util.UUID.randomUUID()}.jpg"
        val uploaded = storage.uploadImage(imageUri, MediaBucket.WORLDS, path)
        if (uploaded !is Resource.Success) return false
        if (!store.updateCover(id, uploaded.data)) {
            runCatching { storage.deleteObject(MediaBucket.WORLDS, path) }
            return false
        }
        world.coverUri?.let { old -> runCatching { storage.deleteByPublicUrl(old) } }
        _serverWorlds.value = _serverWorlds.value.map {
            if (it.id == id) it.copy(coverUri = uploaded.data) else it
        }
        return true
    }

    override suspend fun deleteCommunity(id: String): Boolean {
        val serverWorld = _serverWorlds.value.firstOrNull { it.id == id }
        if (serverWorld != null) {
            if (!serverWorld.createdByMe || remoteWorlds?.delete(id) != true) return false
            _serverWorlds.value = _serverWorlds.value.filterNot { it.id == id }
            return true
        }
        return false
    }


    override suspend fun requestWorldMembership(communityId: String): Boolean =
        remoteWorlds?.requestMembership(communityId) == true

    override suspend fun worldMembershipRequests(communityId: String): List<WorldJoinRequest> =
        remoteWorlds?.membershipRequests(communityId).orEmpty()

    override suspend fun reviewWorldRequest(requestId: String, approve: Boolean): Boolean {
        val success = remoteWorlds?.reviewMembership(requestId, approve) == true
        if (success) refresh()
        return success
    }

    override suspend fun inviteWorldMember(communityId: String, recipientId: String): Boolean =
        remoteWorlds?.inviteUser(communityId, recipientId) == true

    override suspend fun inviteWorldMemberByUsername(communityId: String, username: String): Boolean =
        remoteWorlds?.inviteByUsername(communityId, username) == true

    override suspend fun worldInvitations(): List<WorldInvitation> =
        remoteWorlds?.invitations().orEmpty()

    override suspend fun respondWorldInvitation(invitationId: String, accept: Boolean): Boolean {
        val ok = remoteWorlds?.respondToInvitation(invitationId, accept) == true
        if (ok) refresh()
        return ok
    }

    override suspend fun setWorldMemberRole(communityId: String, memberId: String, role: CommunityRole): Boolean {
        val ok = remoteWorlds?.setMemberRole(communityId, memberId, role) == true
        if (ok) refreshCommunityMembers(communityId)
        return ok
    }

    override suspend fun removeWorldMember(communityId: String, memberId: String, ban: Boolean): Boolean {
        val ok = remoteWorlds?.removeMember(communityId, memberId, ban) == true
        if (ok) refreshCommunityMembers(communityId)
        return ok
    }

    override suspend fun worldPostComments(postId: String): List<WorldComment> =
        remoteWorlds?.comments(postId).orEmpty()

    override suspend fun addWorldPostComment(postId: String, parentId: String?, text: String): Boolean =
        remoteWorlds?.addComment(postId, parentId, text) == true

    override suspend fun deleteWorldPostComment(commentId: String): Boolean =
        remoteWorlds?.deleteComment(commentId) == true

    override suspend fun reportWorldPost(communityId: String, postId: String, reason: String): Boolean =
        remoteWorlds?.reportPost(communityId, postId, reason) == true

    override suspend fun worldReports(communityId: String): List<WorldReport> =
        remoteWorlds?.reports(communityId).orEmpty()

    override suspend fun dismissWorldReport(reportId: String): Boolean =
        remoteWorlds?.dismissReport(reportId) == true

    override suspend fun setWorldEventAttendance(
        communityId: String, eventId: String, attending: Boolean
    ): Boolean {
        val ok = remoteWorlds?.setEventAttendance(eventId, attending) == true
        if (ok) refreshCommunityMembers(communityId)
        return ok
    }

    override suspend fun createWorldEvent(communityId: String, title: String, location: String, startsAt: Long): Boolean {
        val ok = remoteWorlds?.createEvent(communityId, title, location, startsAt) == true
        if (ok) refreshCommunityMembers(communityId)
        return ok
    }

    override suspend fun searchCommunities(query: String): List<Community> {
        val q = query.trim().take(80)
        if (q.isBlank()) return emptyList()
        val remoteResults = remoteWorlds?.list(offset = 0, limit = 60, search = q)
        val localMatches = allCommunities().filter {
            it.name.contains(q, ignoreCase = true) ||
                it.description.contains(q, ignoreCase = true) ||
                it.rules.any { rule -> rule.contains(q, ignoreCase = true) }
        }
        return ((remoteResults ?: emptyList()) + localMatches)
            .distinctBy { it.id }
            .filter { it.privacy == WorldPrivacy.PUBLIC_LISTED || it.createdByMe || it.isJoinedLocally }
    }

}
