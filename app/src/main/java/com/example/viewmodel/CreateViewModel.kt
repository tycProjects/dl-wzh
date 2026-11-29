package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.media.MediaProcessor
import com.example.data.model.AudienceType
import com.example.data.model.CreateDraft
import com.example.data.model.CropAspect
import com.example.data.model.EditableMediaItem
import com.example.data.model.MediaFilter
import com.example.data.model.MediaKind
import com.example.data.model.SharedAlbum
import com.example.data.model.UserAccount
import com.example.data.repository.SocialRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.TimeoutException

data class CreateUiState(
    val isStoryMode: Boolean = false,
    val mediaItems: List<EditableMediaItem> = emptyList(),
    val selectedIndex: Int = 0,
    val caption: String = "",
    val hashtagsText: String = "",
    val location: String = "",
    val audience: AudienceType = AudienceType.FRIENDS,
    val selectedFriendUids: Set<String> = emptySet(),
    val selectedAlbumId: String? = null,
    val isPublishing: Boolean = false,
    val progress: Float = 0f,
    val error: String? = null
)

class CreateViewModel(
    private val socialRepo: SocialRepository
) : ViewModel() {

    private val _state = MutableStateFlow(CreateUiState())
    val state: StateFlow<CreateUiState> = _state.asStateFlow()

    fun setStoryMode(storyMode: Boolean) {
        _state.update { it.copy(isStoryMode = storyMode) }
    }

    fun setDefaultAudience(audience: AudienceType) {
        _state.update {
            if (it.mediaItems.isEmpty() && it.caption.isBlank()) it.copy(audience = audience) else it
        }
    }

    fun addPickedUris(uris: List<Uri>, context: Context) {
        if (uris.isEmpty()) return
        val newItems = uris.map { uri ->
            val mime = context.contentResolver.getType(uri) ?: ""
            EditableMediaItem(
                uriString = uri.toString(),
                isVideo = mime.startsWith("video/")
            )
        }
        _state.update { current ->
            val combined = (current.mediaItems + newItems).take(8)
            current.copy(
                mediaItems = combined,
                selectedIndex = current.mediaItems.size.coerceAtMost(combined.lastIndex.coerceAtLeast(0)),
                error = null
            )
        }
    }

    fun addCapturedMedia(uri: Uri, isVideo: Boolean) {
        _state.update { current ->
            val combined = (current.mediaItems + EditableMediaItem(uri.toString(), isVideo)).take(8)
            current.copy(
                mediaItems = combined,
                selectedIndex = combined.lastIndex.coerceAtLeast(0),
                error = null
            )
        }
    }

    fun selectIndex(index: Int) {
        _state.update {
            it.copy(selectedIndex = index.coerceIn(0, (it.mediaItems.size - 1).coerceAtLeast(0)))
        }
    }

    fun removeMediaAt(index: Int) {
        _state.update { current ->
            val updated = current.mediaItems.filterIndexed { i, _ -> i != index }
            current.copy(
                mediaItems = updated,
                selectedIndex = current.selectedIndex.coerceIn(0, (updated.size - 1).coerceAtLeast(0))
            )
        }
    }

    fun updateFilter(filter: MediaFilter) {
        updateSelectedMedia { it.copy(filterName = filter.name) }
    }

    fun rotateSelected90() {
        updateSelectedMedia { it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360) }
    }

    fun updateAspect(aspect: CropAspect) {
        updateSelectedMedia { it.copy(aspectName = aspect.name) }
    }

    fun updateTrim(start: Float, end: Float) {
        updateSelectedMedia {
            it.copy(
                trimStartFraction = start.coerceIn(0f, 0.9f),
                trimEndFraction = end.coerceIn(start + 0.05f, 1f)
            )
        }
    }

    private fun updateSelectedMedia(transform: (EditableMediaItem) -> EditableMediaItem) {
        _state.update { current ->
            val idx = current.selectedIndex
            if (idx !in current.mediaItems.indices) return@update current
            val updated = current.mediaItems.mapIndexed { i, item ->
                if (i == idx) transform(item) else item
            }
            current.copy(mediaItems = updated)
        }
    }

    fun updateCaption(value: String) {
        _state.update { it.copy(caption = value) }
    }

    fun updateHashtags(value: String) {
        _state.update { it.copy(hashtagsText = value) }
    }

    fun updateLocation(value: String) {
        _state.update { it.copy(location = value) }
    }

    fun updateAudience(audience: AudienceType) {
        _state.update { it.copy(audience = audience) }
    }

    fun toggleSpecificFriend(uid: String) {
        _state.update { current ->
            val next = current.selectedFriendUids.toMutableSet()
            if (!next.add(uid)) next.remove(uid)
            current.copy(selectedFriendUids = next)
        }
    }

    fun selectAlbumId(albumId: String?) {
        _state.update { it.copy(selectedAlbumId = albumId) }
    }

    fun buildDraft(): CreateDraft {
        val s = _state.value
        return CreateDraft(
            id = UUID.randomUUID().toString(),
            caption = s.caption,
            hashtagsText = s.hashtagsText,
            location = s.location,
            audienceName = s.audience.name,
            mediaItems = s.mediaItems,
            savedAtMillis = System.currentTimeMillis()
        )
    }

    fun loadDraft(draft: CreateDraft) {
        _state.update {
            CreateUiState(
                mediaItems = draft.mediaItems,
                caption = draft.caption,
                hashtagsText = draft.hashtagsText,
                location = draft.location,
                audience = AudienceType.fromRaw(draft.audienceName)
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private suspend fun cleanupUploadedOriginalAssets(ids: List<String>) {
        if (ids.isEmpty()) return
        withContext(NonCancellable) {
            ids.filter { it.isNotBlank() }.forEach { id ->
                socialRepo.deleteOriginalMediaAsset(id)
            }
        }
    }

    fun publish(
        context: Context,
        author: UserAccount,
        allFriendUids: List<String>,
        selectedAlbum: SharedAlbum? = null,
        timeoutErrorMsg: String = "Upload timed out. Please check your connection and retry.",
        mediaErrorMsg: String = "Unable to process selected media",
        onSuccess: () -> Unit
    ) {
        val s = _state.value
        if (s.mediaItems.isEmpty() || s.isPublishing) return

        viewModelScope.launch {
            _state.update { it.copy(isPublishing = true, progress = 0.08f, error = null) }
            val uploadedOrigIds = mutableListOf<String>()
            try {
                val allowedFriends = when (s.audience) {
                    AudienceType.FRIENDS -> allFriendUids
                    AudienceType.SPECIFIC -> s.selectedFriendUids.toList()
                    else -> emptyList()
                }

                if (s.isStoryMode) {
                    val first = s.mediaItems.first()
                    val uri = Uri.parse(first.uriString)
                    val filter = MediaFilter.fromRaw(first.filterName)
                    val aspect = CropAspect.entries.firstOrNull { it.name == first.aspectName } ?: CropAspect.ORIGINAL
                    _state.update { it.copy(progress = 0.35f) }
                    val data = if (first.isVideo) {
                        MediaProcessor.extractVideoThumbnailBase64(context, uri, first.trimStartFraction, maxBytes = 150_000)
                    } else {
                        MediaProcessor.processImageToBase64(
                            context = context,
                            uri = uri,
                            filter = filter,
                            rotationDegrees = first.rotationDegrees,
                            cropAspect = aspect,
                            maxDimension = 720,
                            maxBytes = 160_000
                        )
                    }
                    if (data == null) {
                        _state.update { it.copy(error = mediaErrorMsg) }
                        return@launch
                    }
                    var storyOrigId: String? = null
                    if (!first.isVideo) {
                        val origPayload = MediaProcessor.prepareOriginalPhotoPayload(
                            context = context,
                            uri = uri,
                            filter = filter,
                            rotationDegrees = first.rotationDegrees,
                            cropAspect = aspect
                        )
                        if (origPayload != null) {
                            val origRes = socialRepo.uploadOriginalMediaAsset(
                                payload = origPayload,
                                audience = s.audience,
                                allowedUids = allowedFriends
                            )
                            if (origRes.isFailure) {
                                throw origRes.exceptionOrNull() ?: IllegalStateException(mediaErrorMsg)
                            }
                            storyOrigId = origRes.getOrNull()?.also { uploadedOrigIds.add(it) }
                        }
                    }
                    _state.update { it.copy(progress = 0.85f) }
                    val res = socialRepo.createStory(
                        author = author,
                        mediaKind = if (first.isVideo) MediaKind.VIDEO else MediaKind.PHOTO,
                        mediaData = data,
                        mediaLocalUri = if (first.isVideo) first.uriString else null,
                        originalMediaId = storyOrigId,
                        caption = s.caption,
                        audience = s.audience,
                        allowedFriendUids = allowedFriends
                    )
                    if (res.isSuccess) {
                        _state.value = CreateUiState(audience = AudienceType.fromRaw(author.defaultAudience))
                        onSuccess()
                    } else {
                        cleanupUploadedOriginalAssets(uploadedOrigIds)
                        val err = res.exceptionOrNull()
                        val msg = if (err is TimeoutException) timeoutErrorMsg else (err?.localizedMessage ?: "Failed to publish story")
                        _state.update { it.copy(error = msg) }
                    }
                    return@launch
                }

                // Multi-media post
                val perItemBudget = (520_000 / s.mediaItems.size.coerceAtLeast(1)).coerceIn(60_000, 150_000)
                val types = mutableListOf<String>()
                val dataList = mutableListOf<String>()
                val localUris = mutableListOf<String>()
                val filters = mutableListOf<String>()
                val rotations = mutableListOf<Long>()
                val originalIds = mutableListOf<String>()
                val origAllowed = if (selectedAlbum != null) {
                    (allowedFriends + selectedAlbum.memberUids).distinct()
                } else {
                    allowedFriends
                }

                s.mediaItems.forEachIndexed { index, item ->
                    val uri = Uri.parse(item.uriString)
                    val filter = MediaFilter.fromRaw(item.filterName)
                    val aspect = CropAspect.entries.firstOrNull { it.name == item.aspectName } ?: CropAspect.ORIGINAL
                    val encoded = if (item.isVideo) {
                        MediaProcessor.extractVideoThumbnailBase64(context, uri, item.trimStartFraction, maxBytes = perItemBudget)
                    } else {
                        MediaProcessor.processImageToBase64(
                            context = context,
                            uri = uri,
                            filter = filter,
                            rotationDegrees = item.rotationDegrees,
                            cropAspect = aspect,
                            maxDimension = if (s.mediaItems.size > 2) 600 else 720,
                            maxBytes = perItemBudget
                        )
                    }
                    if (encoded == null) {
                        cleanupUploadedOriginalAssets(uploadedOrigIds)
                        _state.update { it.copy(error = mediaErrorMsg) }
                        return@launch
                    }

                    var origId = ""
                    if (!item.isVideo) {
                        val origPayload = MediaProcessor.prepareOriginalPhotoPayload(
                            context = context,
                            uri = uri,
                            filter = filter,
                            rotationDegrees = item.rotationDegrees,
                            cropAspect = aspect
                        )
                        if (origPayload != null) {
                            val origRes = socialRepo.uploadOriginalMediaAsset(
                                payload = origPayload,
                                audience = s.audience,
                                allowedUids = origAllowed,
                                albumId = selectedAlbum?.id
                            )
                            if (origRes.isFailure) {
                                throw origRes.exceptionOrNull() ?: IllegalStateException(mediaErrorMsg)
                            }
                            origId = origRes.getOrNull().orEmpty()
                            if (origId.isNotBlank()) uploadedOrigIds.add(origId)
                        }
                    }
                    types.add(if (item.isVideo) MediaKind.VIDEO.name else MediaKind.PHOTO.name)
                    dataList.add(encoded)
                    localUris.add(if (item.isVideo) item.uriString else "")
                    filters.add(item.filterName)
                    rotations.add(item.rotationDegrees.toLong())
                    originalIds.add(origId)

                    val pct = 0.15f + 0.65f * ((index + 1).toFloat() / s.mediaItems.size)
                    _state.update { it.copy(progress = pct) }
                }

                if (dataList.isEmpty()) {
                    cleanupUploadedOriginalAssets(uploadedOrigIds)
                    _state.update { it.copy(error = mediaErrorMsg) }
                    return@launch
                }

                val parsedTags = (s.hashtagsText + " " + s.caption)
                    .split(Regex("\\s+"))
                    .filter { it.startsWith("#") && it.length > 1 }
                    .map { it.removePrefix("#").lowercase().replace(Regex("[^a-z0-9_\\p{L}]"), "") }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(20)

                _state.update { it.copy(progress = 0.88f) }
                val res = socialRepo.createPost(
                    author = author,
                    caption = s.caption,
                    hashtags = parsedTags,
                    location = s.location,
                    mediaTypes = types,
                    mediaDataList = dataList,
                    mediaLocalUris = localUris,
                    mediaFilters = filters,
                    mediaRotations = rotations,
                    mediaOriginalIds = originalIds.takeIf { list -> list.any { it.isNotBlank() } } ?: emptyList(),
                    audience = s.audience,
                    allowedFriendUids = allowedFriends
                )
                if (res.isSuccess) {
                    if (selectedAlbum != null) {
                        for (idx in types.indices) {
                            socialRepo.addAlbumItem(
                                album = selectedAlbum,
                                uploader = author,
                                mediaKind = MediaKind.fromRaw(types[idx]),
                                mediaData = dataList[idx],
                                mediaLocalUri = localUris[idx].takeIf { it.isNotBlank() },
                                originalMediaId = originalIds.getOrNull(idx)?.takeIf { it.isNotBlank() },
                                caption = s.caption
                            )
                        }
                    }
                    _state.value = CreateUiState(audience = AudienceType.fromRaw(author.defaultAudience))
                    onSuccess()
                } else {
                    cleanupUploadedOriginalAssets(uploadedOrigIds)
                    val err = res.exceptionOrNull()
                    val msg = if (err is TimeoutException) timeoutErrorMsg else (err?.localizedMessage ?: "Failed to publish post")
                    _state.update { it.copy(error = msg) }
                }
            } catch (e: TimeoutCancellationException) {
                cleanupUploadedOriginalAssets(uploadedOrigIds)
                _state.update { it.copy(error = timeoutErrorMsg) }
            } catch (e: CancellationException) {
                cleanupUploadedOriginalAssets(uploadedOrigIds)
                throw e
            } catch (t: Throwable) {
                cleanupUploadedOriginalAssets(uploadedOrigIds)
                val msg = if (t is TimeoutException) timeoutErrorMsg else (t.localizedMessage ?: mediaErrorMsg)
                _state.update { it.copy(error = msg) }
            } finally {
                _state.update { current ->
                    if (current.isPublishing || current.progress != 0f) {
                        current.copy(isPublishing = false, progress = 0f)
                    } else {
                        current
                    }
                }
            }
        }
    }
}
