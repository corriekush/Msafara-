package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Roadtrip
import com.example.data.StoriesRepository
import com.example.data.Story
import com.example.data.StoryAuthorRole
import com.example.data.StoryComment
import com.example.data.StoryMediaType
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MomentsViewModel(
    private val storiesRepository: StoriesRepository,
    val currentUserId: String
) : ViewModel() {

    val isSignedIn: Boolean
        get() = currentUserId.isNotBlank()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val storiesState: StateFlow<UiState<List<Story>>> =
        storiesRepository.observeStories()
            .map<List<Story>, UiState<List<Story>>> { UiState.Success(it) }
            .catch { error -> handleFlowError(error, "moments") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    fun observeHostStories(hostId: String): StateFlow<UiState<List<Story>>> =
        if (hostId.isNotBlank()) {
            storiesRepository.observeHostStories(hostId)
                .map<List<Story>, UiState<List<Story>>> { UiState.Success(it) }
                .catch { error -> handleFlowError(error, "host moments") { emit(it) } }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf(UiState.Success(emptyList<Story>()))
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))
        }

    fun observePublicHostTrips(hostId: String): StateFlow<UiState<List<Roadtrip>>> =
        if (hostId.isNotBlank()) {
            storiesRepository.observePublicHostTrips(hostId)
                .map<List<Roadtrip>, UiState<List<Roadtrip>>> { UiState.Success(it) }
                .catch { error -> handleFlowError(error, "host trips") { emit(it) } }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf(UiState.Success(emptyList<Roadtrip>()))
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))
        }

    fun observeIsLiked(storyId: String): StateFlow<Boolean> =
        if (isSignedIn && storyId.isNotBlank()) {
            storiesRepository.observeIsLiked(storyId, currentUserId)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)
        } else {
            flowOf(false).stateIn(viewModelScope, SharingStarted.Eagerly, false)
        }

    fun observeComments(storyId: String): StateFlow<UiState<List<StoryComment>>> =
        if (storyId.isNotBlank()) {
            storiesRepository.observeComments(storyId)
                .map<List<StoryComment>, UiState<List<StoryComment>>> { UiState.Success(it) }
                .catch { error -> handleFlowError(error, "comments") { emit(it) } }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf(UiState.Success(emptyList<StoryComment>()))
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))
        }

    fun consumeMessage() {
        _message.value = null
    }

    fun showMessage(text: String) {
        _message.value = text
    }

    fun createStory(
        authorName: String,
        authorAvatarBase64: String,
        authorRole: StoryAuthorRole,
        hostId: String,
        hostName: String,
        linkedTripId: String,
        linkedTripTitle: String,
        mediaType: StoryMediaType,
        mediaBase64: String,
        videoUrl: String,
        durationSec: Int,
        caption: String,
        location: String,
        onSuccess: (String) -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = storiesRepository.createStory(
                authorName = authorName,
                authorAvatarBase64 = authorAvatarBase64,
                authorRole = authorRole,
                hostId = hostId,
                hostName = hostName,
                linkedTripId = linkedTripId,
                linkedTripTitle = linkedTripTitle,
                mediaType = mediaType,
                mediaBase64 = mediaBase64,
                videoUrl = videoUrl,
                durationSec = durationSec,
                caption = caption,
                location = location
            )
            _isSubmitting.value = false
            result.onSuccess { storyId ->
                _message.value = if (mediaType == StoryMediaType.CLIP) "Clip shared!" else "Photo posted!"
                onSuccess(storyId)
            }.onFailure { err ->
                _message.value = err.message ?: "Could not publish post."
            }
        }
    }

    fun toggleLike(storyId: String) {
        viewModelScope.launch {
            val result = storiesRepository.toggleLike(storyId)
            result.onFailure { err ->
                _message.value = err.message ?: "Could not update like."
            }
        }
    }

    fun addComment(
        storyId: String,
        authorName: String,
        text: String,
        onSuccess: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = storiesRepository.addComment(storyId, authorName, text)
            _isSubmitting.value = false
            result.onSuccess {
                onSuccess()
            }.onFailure { err ->
                _message.value = err.message ?: "Could not post comment."
            }
        }
    }

    fun deleteComment(storyId: String, commentId: String) {
        viewModelScope.launch {
            val result = storiesRepository.deleteComment(storyId, commentId)
            result.onFailure { err ->
                _message.value = err.message ?: "Could not delete comment."
            }
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            val result = storiesRepository.deleteStory(storyId)
            result.onSuccess {
                _message.value = "Post deleted."
            }.onFailure { err ->
                _message.value = err.message ?: "Could not delete post."
            }
        }
    }

    private suspend fun handleFlowError(
        error: Throwable,
        contextLabel: String,
        emitError: suspend (UiState.Error) -> Unit
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $contextLabel", rootError)
        emitError(UiState.Error(rootError.message ?: "Unable to load $contextLabel."))
    }

    companion object {
        private const val TAG = "MomentsVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
