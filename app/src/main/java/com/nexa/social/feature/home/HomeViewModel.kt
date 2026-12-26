package com.nexa.social.feature.home

import com.nexa.social.domain.repository.AuthRepository
import com.nexa.social.domain.repository.CommentRepository
import com.nexa.social.domain.repository.FeedRepository
import com.nexa.social.domain.repository.GatheringRepository
import com.nexa.social.domain.repository.NotificationRepository
import com.nexa.social.domain.repository.PostRepository
import com.nexa.social.domain.repository.StoryRepository
import com.nexa.social.domain.repository.UserRepository
import com.nexa.social.domain.repository.WellbeingRepository
import com.nexa.social.domain.model.User
import com.nexa.social.domain.model.accountUserId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.storage.PreferenceStorage
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.FeedType
import com.nexa.social.domain.model.Gathering
import com.nexa.social.domain.model.Post
import com.nexa.social.domain.model.PostComment
import com.nexa.social.domain.model.StoryGroup
import com.nexa.social.domain.model.WellbeingPlan

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val feedRepository: FeedRepository,
    private val postRepository: PostRepository,
    private val commentRepository: CommentRepository,
    private val preferenceStorage: PreferenceStorage,
    notificationRepository: NotificationRepository,
    private val storyRepository: StoryRepository,
    gatheringRepository: GatheringRepository,
    authRepository: AuthRepository,
    wellbeingRepository: WellbeingRepository,
    online: Flow<Boolean> = flowOf(true),
    userRepository: UserRepository? = null
) : ViewModel() {


    val userId: StateFlow<String?> = authRepository.session
        .map { it.accountUserId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val currentUser: StateFlow<User?> = (userRepository?.currentUser ?: flowOf(null))
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    val feedType: StateFlow<FeedType> = preferenceStorage.feedType
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FeedType.LATEST)

    val feed: StateFlow<List<Post>> = feedType
        .flatMapLatest { feedRepository.observeFeed(it) }
        .catch {
            Log.e("HomeViewModel", "Feed flow failed; showing an empty feed", it)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unreadCount: StateFlow<Int> = notificationRepository.observeUnreadCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val wellbeingPlan: StateFlow<WellbeingPlan> = wellbeingRepository.plan
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WellbeingPlan())

    val storyGroups: StateFlow<List<StoryGroup>> = storyRepository.observeStoryGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val nextGathering: StateFlow<Gathering?> = gatheringRepository.observeUpcoming()
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            combine(feed, online) { posts, connected ->
                if (connected) posts.filter { it.commentCount > 0 }.take(12).map { it.id } else emptyList()
            }.distinctUntilChanged().collectLatest { ids ->
                    for (id in ids) {
                        try { commentRepository.prefetchOfflineComments(id) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { }
                    }
                }
        }
    }

    fun setFeedType(type: FeedType) {
        viewModelScope.launch { preferenceStorage.setFeedType(type) }
    }

    fun observeCommentPreview(postId: String, count: Int = 1): Flow<List<PostComment>> = flow {
        if (count <= 0) emit(emptyList()) else emit(commentRepository.getCommentPreview(postId))
    }.catch { emit(emptyList()) }

    fun refreshHome() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                runCatching { postRepository.refresh() }
                runCatching { storyRepository.refresh() }
                // Keep pull-to-refresh feedback visible briefly on fast local/cached responses.
                delay(350)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun loadMore() {
        if (_isLoadingMore.value || _isRefreshing.value) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            try {
                runCatching { postRepository.loadMoreFeed() }
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    fun toggleLike(postId: String, reaction: String? = null) {
        viewModelScope.launch { runCatching { postRepository.toggleLike(postId, reaction) } }
    }

    fun toggleSave(postId: String) {
        viewModelScope.launch { runCatching { postRepository.toggleSave(postId) } }
    }

    fun recordShare(postId: String) {
        viewModelScope.launch {
            runCatching { postRepository.incrementShare(postId) }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch { postRepository.deletePost(postId) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = nexaApplication().container
                HomeViewModel(
                    feedRepository = container.feedRepository,
                    postRepository = container.postRepository,
                    commentRepository = container.commentRepository,
                    preferenceStorage = container.preferenceStorage,
                    notificationRepository = container.notificationRepository,
                    storyRepository = container.storyRepository,
                    gatheringRepository = container.gatheringRepository,
                    authRepository = container.authRepository,
                    wellbeingRepository = container.wellbeingRepository,
                    online = container.isOnline,
                    userRepository = container.userRepository
                )
            }
        }
    }
}
