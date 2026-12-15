package com.kuotix.app.core.update

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val Context.updateDataStore: DataStore<Preferences> by preferencesDataStore(name = "kuotix_update_prefs")

private val LAST_CHECK_AT = longPreferencesKey("last_check_at")
private val SNOOZE_UNTIL = longPreferencesKey("snooze_until")

@Singleton
class UpdateStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun lastCheckAt(): Long = context.updateDataStore.data.first()[LAST_CHECK_AT] ?: 0L

    suspend fun snoozeUntil(): Long = context.updateDataStore.data.first()[SNOOZE_UNTIL] ?: 0L

    suspend fun setLastCheckAt(value: Long) {
        context.updateDataStore.edit { it[LAST_CHECK_AT] = value }
    }

    suspend fun setSnoozeUntil(value: Long) {
        context.updateDataStore.edit { it[SNOOZE_UNTIL] = value }
    }
}
