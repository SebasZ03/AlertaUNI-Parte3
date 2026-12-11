package com.erns.alertauni.services

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

private val Context.notificationEventsDataStore by preferencesDataStore(name = "notification_events")

internal fun updatedNotificationEventIds(
    stored: String,
    eventId: String,
    limit: Int
): List<String>? {
    require(limit > 0)
    val existing = stored.split('\n').filter(String::isNotEmpty).distinct()
    if (eventId in existing) return null
    return (existing + eventId).takeLast(limit)
}

@Singleton
class NotificationEventStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val dataStore = context.notificationEventsDataStore
    private val eventIdsKey = stringPreferencesKey("shown_event_ids")

    suspend fun markIfNew(eventId: String): Boolean {
        require(eventId.isNotBlank() && '\n' !in eventId && '\r' !in eventId)
        var added = false
        dataStore.edit { preferences ->
            val updated = updatedNotificationEventIds(
                preferences[eventIdsKey].orEmpty(),
                eventId,
                MAX_EVENT_IDS
            )
            if (updated != null) {
                preferences[eventIdsKey] = updated.joinToString("\n")
                added = true
            }
        }
        return added
    }

    private companion object {
        const val MAX_EVENT_IDS = 100
    }
}
