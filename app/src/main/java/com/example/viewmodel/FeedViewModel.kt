package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AudienceType
import com.example.data.model.ExploreMediaFilter
import com.example.data.model.MediaKind
import com.example.data.model.Post
import com.example.data.model.PostComment
import com.example.data.model.PostReaction
import com.example.data.model.ReactionType
import com.example.data.model.Story
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.repository.SocialRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FeedViewModel(
    private val socialRepo: SocialRepository,
    private val currentUserId: String
) : ViewModel() {

    val postsState: StateFlow<UiState<List<Post>>> = socialRepo.observeVisiblePosts(currentUserId)
        .map<List<Post>, UiState<List<Post>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fs == null && error is CancellationException) throw error
            val root = fs ?: error
            Log.w("FeedVM", "Error observing posts", root)
            emit(UiState.Error(root.message ?: "Failed to load feed"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val storiesState: StateFlow<UiState<List<Story>>> = socialRepo.observeActiveStories(currentUserId)
        .map<List<Story>, UiState<List<Story>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fs == null && error is CancellationException) throw error
            val root = fs ?: error
            Log.w("FeedVM", "Error observing stories", root)
            emit(UiState.Error(root.message ?: "Failed to load stories"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val savedPostIds: StateFlow<Set<String>> = socialRepo.observeSavedPostIds(currentUserId)
        .catch { error ->
            val fs = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    // Active post for comments / reactions sheet
    private val _activePost = MutableStateFlow<Post?>(null)
    val activePost: StateFlow<Post?> = _activePost.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activePostComments: StateFlow<UiState<List<PostComment>>> = _activePost
        .flatMapLatest { post ->
            if (post == null) flowOf(UiState.Success(emptyList()))
            else socialRepo.observeComments(post, currentUserId)
                .map<List<PostComment>, UiState<List<PostComment>>> { UiState.Success(it) }
                .catch { error ->
                    val fs = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fs == null && error is CancellationException) throw error
                    emit(UiState.Error((fs ?: error).message ?: "Failed to load comments"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    @OptIn(ExperimentalCoroutinesApi::class)
    val activePostReactions: StateFlow<List<PostReaction>> = _activePost
        .flatMapLatest { post ->
            if (post == null) flowOf(emptyList())
            else socialRepo.observePostReactions(post, currentUserId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Explore query & filter state
    private val _exploreQuery = MutableStateFlow("")
    val exploreQuery: StateFlow<String> = _exploreQuery.asStateFlow()

    private val _exploreFilter = MutableStateFlow(ExploreMediaFilter.ALL)
    val exploreFilter: StateFlow<ExploreMediaFilter> = _exploreFilter.asStateFlow()

    // Track locally reacted post IDs for instant tactile feedback
    private val _myReactionsCache = MutableStateFlow<Map<String, ReactionType>>(emptyMap())
    val myReactionsCache: StateFlow<Map<String, ReactionType>> = _myReactionsCache.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun setExploreQuery(q: String) {
        _exploreQuery.value = q
    }

    fun setExploreFilter(filter: ExploreMediaFilter) {
        _exploreFilter.value = filter
    }

    fun openPostComments(post: Post?) {
        _activePost.value = post
    }

    fun toggleReaction(post: Post, reaction: ReactionType, actor: UserAccount) {
        val prev = _myReactionsCache.value[post.id]
        val nextMap = _myReactionsCache.value.toMutableMap()
        if (prev == reaction) nextMap.remove(post.id) else nextMap[post.id] = reaction
        _myReactionsCache.value = nextMap

        viewModelScope.launch {
            val res = socialRepo.toggleReaction(post, reaction, actor)
            if (res.isFailure) {
                _feedbackMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun addComment(
        post: Post,
        author: UserAccount,
        text: String,
        parentCommentId: String?,
        mentionedUids: List<String>,
        onSuccess: () -> Unit
    ) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val res = socialRepo.addComment(post, author, text, parentCommentId, mentionedUids)
            if (res.isSuccess) {
                onSuccess()
            } else {
                _feedbackMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun toggleSave(postId: String, savedText: String, unsavedText: String) {
        val currentlySaved = savedPostIds.value.contains(postId)
        viewModelScope.launch {
            val res = socialRepo.toggleSavePost(postId, currentlySaved)
            if (res.isSuccess) {
                _feedbackMessage.value = if (currentlySaved) unsavedText else savedText
            } else {
                _feedbackMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun deletePost(postId: String, deletedText: String) {
        viewModelScope.launch {
            val res = socialRepo.deletePost(postId)
            if (res.isSuccess) {
                _feedbackMessage.value = deletedText
            } else {
                _feedbackMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun deletePostPhotoAt(post: Post, photoIndex: Int, deletedText: String) {
        viewModelScope.launch {
            val res = socialRepo.deletePostPhotoAt(post, photoIndex)
            if (res.isSuccess) {
                _feedbackMessage.value = deletedText
            } else {
                _feedbackMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun sharePostToFriend(
        recipientUid: String,
        post: Post,
        note: String,
        sender: UserAccount,
        successText: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val res = socialRepo.sharePostToFriend(recipientUid, post, note, sender)
            if (res.isSuccess) {
                _feedbackMessage.value = successText
                onDone()
            } else {
                _feedbackMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun filterPublicPosts(posts: List<Post>, blockedUids: List<String>): List<Post> {
        val q = _exploreQuery.value.trim().lowercase()
        val filter = _exploreFilter.value
        return posts.filter { post ->
            post.audience == AudienceType.PUBLIC.name &&
                post.authorId !in blockedUids &&
                when (filter) {
                    ExploreMediaFilter.ALL -> true
                    ExploreMediaFilter.PHOTOS -> post.mediaTypes.any { it == MediaKind.PHOTO.name }
                    ExploreMediaFilter.VIDEOS -> post.mediaTypes.any { it == MediaKind.VIDEO.name }
                } &&
                (q.isEmpty() ||
                    post.caption.lowercase().contains(q) ||
                    post.authorHandle.lowercase().contains(q.removePrefix("@")) ||
                    post.authorName.lowercase().contains(q) ||
                    post.hashtags.any { it.lowercase().contains(q.removePrefix("#")) })
        }
    }
}
