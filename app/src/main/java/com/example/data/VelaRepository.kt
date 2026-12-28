package com.example.data

import kotlinx.coroutines.flow.Flow

class VelaRepository(
    private val database: VelaDatabase,
    private val preferencesStore: AssistantPreferencesStore
) {
    val wakeWords: Flow<List<WakeWordEntity>> = database.wakeWordDao().observeAll()
    val routines: Flow<List<RoutineEntity>> = database.routineDao().observeAll()
    val history: Flow<List<CommandHistoryEntity>> = database.commandHistoryDao().observeRecent()
    val contactAliases: Flow<List<ContactAliasEntity>> = database.contactAliasDao().observeAll()
    val preferences: Flow<AssistantPreferences> = preferencesStore.preferencesFlow

    suspend fun getEnabledWakeWords(): List<WakeWordEntity> =
        database.wakeWordDao().getEnabledOnce()

    suspend fun addWakeWord(phrase: String): Long =
        database.wakeWordDao().insert(WakeWordEntity(phrase = phrase.trim()))

    suspend fun updateWakeWord(wakeWord: WakeWordEntity) =
        database.wakeWordDao().update(wakeWord)

    suspend fun setWakeWordEnabled(id: Long, enabled: Boolean) =
        database.wakeWordDao().setEnabled(id, enabled)

    suspend fun incrementWakeMatchCount(id: Long) =
        database.wakeWordDao().incrementMatchCount(id)

    suspend fun deleteWakeWord(id: Long) =
        database.wakeWordDao().deleteById(id)

    suspend fun getEnabledRoutines(): List<RoutineEntity> =
        database.routineDao().getEnabledOnce()

    suspend fun saveRoutine(routine: RoutineEntity): Long =
        if (routine.id == 0L) database.routineDao().insert(routine)
        else {
            database.routineDao().update(routine)
            routine.id
        }

    suspend fun setRoutineEnabled(id: Long, enabled: Boolean) =
        database.routineDao().setEnabled(id, enabled)

    suspend fun markRoutineRun(id: Long) =
        database.routineDao().markRun(id, System.currentTimeMillis())

    suspend fun deleteRoutine(id: Long) =
        database.routineDao().deleteById(id)

    suspend fun getContactAliasesOnce(): List<ContactAliasEntity> =
        database.contactAliasDao().getAllOnce()

    suspend fun saveContactAlias(alias: ContactAliasEntity): Long =
        if (alias.id == 0L) database.contactAliasDao().insert(alias)
        else {
            database.contactAliasDao().update(alias)
            alias.id
        }

    suspend fun deleteContactAlias(id: Long) =
        database.contactAliasDao().deleteById(id)

    suspend fun recordCommand(
        transcript: String,
        source: CommandSource,
        responseSummary: String,
        status: CommandStatus
    ) {
        database.commandHistoryDao().insert(
            CommandHistoryEntity(
                transcript = transcript.trim(),
                source = source.name,
                responseSummary = responseSummary.trim(),
                status = status.name
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) =
        database.commandHistoryDao().deleteById(id)

    suspend fun clearHistory() =
        database.commandHistoryDao().clearAll()

    suspend fun setOnlineAiEnabled(enabled: Boolean) = preferencesStore.setOnlineAiEnabled(enabled)
    suspend fun setPreferOfflineSpeech(prefer: Boolean) = preferencesStore.setPreferOfflineSpeech(prefer)
    suspend fun setTtsEnabled(enabled: Boolean) = preferencesStore.setTtsEnabled(enabled)
    suspend fun setSpeechRate(rate: Float) = preferencesStore.setSpeechRate(rate)
    suspend fun setContinuousWakeEnabled(enabled: Boolean) = preferencesStore.setContinuousWakeEnabled(enabled)
    suspend fun setWakeSensitivity(sensitivity: Float) = preferencesStore.setWakeSensitivity(sensitivity)
    suspend fun setHapticsEnabled(enabled: Boolean) = preferencesStore.setHapticsEnabled(enabled)
    suspend fun setSetupBannerDismissed(dismissed: Boolean) = preferencesStore.setSetupBannerDismissed(dismissed)
    suspend fun setAutoSendMessages(enabled: Boolean) = preferencesStore.setAutoSendMessages(enabled)
    suspend fun setRunInBackground(enabled: Boolean) = preferencesStore.setRunInBackground(enabled)
}
