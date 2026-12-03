package com.nexa.social.data.media

import com.nexa.social.core.common.Resource

/** Supabase Storage buckets used by the app. */
enum class MediaBucket(val id: String) {
    POSTS("post-media"),
    STORIES("story-media"),
    PROFILES("profile-media"),
    GROUPS("group-media"),
    MESSAGES("message-media"),
    CLIPS("clips-media"),
    CLIP_COVERS("clip-covers"),
    WORLDS("world-media"),
    PULSE("nexa-pulse"),
    PULSE_VIDEO("nexa-pulse-video"),
    PULSE_AUDIO("nexa-pulse-audio"),
    COMMENT_VOICE("comment-voice")
}

data class StoredMedia(
    val path: String,
    val publicUrl: String?,
    val mimeType: String,
    val displayName: String?,
    val sizeBytes: Long
)

/**
 * Storage boundary consumed by the repositories. It hides whether the bytes live in Supabase
 * Storage, so the profile record only ever stores a URL or an object path.
 */
interface MediaStorage {
    suspend fun uploadImage(
        localUri: String,
        bucket: MediaBucket,
        path: String,
        onProgress: (Float) -> Unit = {}
    ): Resource<String>

    suspend fun uploadAttachment(
        localUri: String,
        path: String
    ): Resource<StoredMedia>

    suspend fun uploadVideo(localUri: String, path: String): Resource<String> =
        Resource.Failure(com.nexa.social.core.common.FailureReason.NOT_CONFIGURED)

    suspend fun uploadVideoToBucket(
        localUri: String,
        bucket: MediaBucket,
        path: String,
        maxBytes: Long,
        onProgress: (Float) -> Unit = {}
    ): Resource<String> = uploadVideo(localUri, path)

    suspend fun cachedCommentVoice(userId: String, path: String): String? = null

    suspend fun uploadCommentVoice(localUri: String, path: String): Resource<String> = Resource.Failure(com.nexa.social.core.common.FailureReason.NOT_CONFIGURED)

    suspend fun uploadPulseAudio(localUri:String,path:String,onProgress:(Float)->Unit = {}):Resource<String> =
        Resource.Failure(com.nexa.social.core.common.FailureReason.NOT_CONFIGURED)

    suspend fun uploadVideoResumable(
        localUri: String,
        path: String,
        uploadUrl: String?,
        offset: Long,
        onCheckpoint: suspend (String?, Long) -> Unit
    ): Resource<String> = uploadVideo(localUri, path)

    suspend fun deleteByPublicUrl(url: String?)

    suspend fun deleteObject(bucket: MediaBucket, path: String)

    suspend fun signedUrl(
        bucket: MediaBucket,
        path: String,
        expiresInSeconds: Long = 3_600L
    ): Resource<String>
}
