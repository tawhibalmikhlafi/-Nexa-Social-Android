package com.nexa.social.domain.repository

import kotlinx.coroutines.flow.Flow

data class ChatPresence(val online:Boolean=false,val lastSeen:Long?=null)

interface PresenceRepository {
    fun observeLastSeen(userId:String):Flow<ChatPresence> = kotlinx.coroutines.flow.flowOf(ChatPresence())
    suspend fun pingNow()
    fun startHeartbeat()
    fun stopHeartbeat()
    suspend fun isOnline(userId: String): Boolean
    fun observeOnline(userId: String): Flow<Boolean>
    suspend fun areOnline(userIds: List<String>): Map<String, Boolean>
}
