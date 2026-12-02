package com.nexa.social.data.local

import com.nexa.social.core.storage.JsonFileStore
import com.nexa.social.domain.model.WellbeingPlan

internal data class WellbeingCache(val plan: WellbeingPlan, val pendingSync: Boolean)

class WellbeingLocalDataSource(private val store: JsonFileStore) {
    internal fun read(userId: String?): WellbeingCache? =
        store.readList<WellbeingCache>(file(userId)).firstOrNull()

    internal fun write(userId: String?, state: WellbeingCache) =
        store.writeList(file(userId), listOf(state))

    internal fun readLegacy(userId: String?, allowUnowned: Boolean = false): WellbeingPlan? {
        val owner = store.readList<String>("wellbeing_owner.json").firstOrNull()
        return if (owner == userId || (allowUnowned && owner == null)) {
            store.readList<WellbeingPlan>("wellbeing.json").firstOrNull()
        } else {
            null
        }
    }

    internal fun claimLegacy(userId: String) {
        val owner = store.readList<String>("wellbeing_owner.json").firstOrNull()
        if (owner == null) store.writeList("wellbeing_owner.json", listOf(userId))
    }

    private fun file(userId: String?): String =
        "wellbeing_plan_${userId?.encodeToByteArray()?.joinToString("") { "%02x".format(it) } ?: "guest"}.json"
}
