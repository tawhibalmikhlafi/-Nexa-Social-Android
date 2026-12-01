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
import com.nexa.social.domain.model.Community
import com.nexa.social.domain.model.CommunityCategory
import com.nexa.social.domain.model.CommunityMember
import com.nexa.social.domain.model.CommunityPost
import com.nexa.social.domain.model.CommunityRole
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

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
        }
        if (userId == null) return
        remoteWorlds?.list()?.let { _serverWorlds.value = it }
    }

    override suspend fun refreshCommunityPosts(communityId: String) = refreshPosts(communityId)

    private suspend fun refreshPosts(worldId: String) {
        refresh()
        if (activeUserId == null) return
        remoteWorlds?.posts(worldId)?.let { incoming ->
            _posts.value = _posts.value.filterNot { it.communityId == worldId } + incoming
        }
    }

    override suspend fun toggleMembership(id: String) {
        val serverWorld = _serverWorlds.value.firstOrNull { it.id == id }
        if (serverWorld != null) {
            if (serverWorld.createdByMe) return
            val joined = !serverWorld.isJoinedLocally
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
    }

    override fun observeCommunityPosts(communityId: String): Flow<List<CommunityPost>> = kotlinx.coroutines.flow.flow {
        refreshPosts(communityId)
        emitAll(_posts.asStateFlow().map { posts ->
            posts.filter { it.communityId == communityId }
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
            val postId = remoteWorlds.createPost(communityId, text, uploadedUrl)
            if (postId == null) {
                uploadedPath?.let { path -> runCatching { mediaStorage?.deleteObject(MediaBucket.WORLDS, path) } }
                throw IllegalStateException("World post could not be saved to server")
            }
            refreshPosts(communityId)
            return _posts.value.firstOrNull { it.id == postId }
                ?: throw IllegalStateException("World post was not returned by server")
        }
        throw IllegalStateException("World server is not configured")
    }

    override suspend fun deleteCommunityPost(postId: String): Boolean {
        val existing = _posts.value.firstOrNull { it.id == postId } ?: return false
        if (remoteWorlds != null) {
            if (!remoteWorlds.deletePost(postId)) return false
            _posts.value = _posts.value.filterNot { it.id == postId }
            if (existing.author.id == remoteWorlds.currentUserId() && existing.imageUri?.contains("/storage/v1/object/public/world-media/") == true) {
                runCatching { mediaStorage?.deleteByPublicUrl(existing.imageUri) }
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
        val created = remoteWorlds.create(name, description, category, privacy, rules)
            ?: return Resource.Failure(FailureReason.NETWORK)
        _serverWorlds.value = listOf(created) + _serverWorlds.value
        return Resource.Success(created)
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
            val updated = serverWorld.copy(name = name.trim(), description = description.trim(), category = category,
                privacy = privacy, rules = rules.map { it.trim() }.filter { it.isNotBlank() })
            _serverWorlds.value = _serverWorlds.value.map { if (it.id == id) updated else it }
            return updated
        }
        return null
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

    override suspend fun searchCommunities(query: String): List<Community> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return emptyList()
        return allCommunities().filter {
            it.name.lowercase().contains(q) || it.description.lowercase().contains(q)
        }
    }

}
