package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "wake_words")
data class WakeWordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val phrase: String,
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val matchCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val triggerPhrase: String,
    val isEnabled: Boolean = true,
    val actionsJson: String,
    val spokenConfirmation: String = "Routine complete.",
    val lastRunAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "contact_aliases")
data class ContactAliasEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val alias: String,
    val contactName: String,
    val phoneNumber: String = "",
    val preferredApp: String = "messenger",
    val createdAt: Long = System.currentTimeMillis()
)

enum class CommandSource(val label: String) {
    LOCAL_COMMAND("Offline"),
    ROUTINE("Routine"),
    ONLINE_AI("AI"),
    OFFLINE_NOTICE("Offline"),
    WAKE_TRIGGER("Wake Word")
}

enum class CommandStatus {
    SUCCESS,
    NEEDS_SETUP,
    ERROR
}

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val transcript: String,
    val source: String,
    val responseSummary: String,
    val status: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    val sourceEnum: CommandSource
        get() = runCatching { CommandSource.valueOf(source) }.getOrDefault(CommandSource.LOCAL_COMMAND)

    val statusEnum: CommandStatus
        get() = runCatching { CommandStatus.valueOf(status) }.getOrDefault(CommandStatus.SUCCESS)
}

enum class RoutineActionType(
    val displayName: String,
    val needsParam: Boolean = false,
    val paramHint: String = ""
) {
    FLASHLIGHT_ON("Flashlight On"),
    FLASHLIGHT_OFF("Flashlight Off"),
    FLASHLIGHT_TOGGLE("Toggle Flashlight"),
    VOLUME_SET("Set Media Volume %", needsParam = true, paramHint = "e.g. 50"),
    VOLUME_MUTE("Mute Volume"),
    VOLUME_UP("Volume Up"),
    VOLUME_DOWN("Volume Down"),
    MEDIA_PLAY_PAUSE("Play / Pause Media"),
    MEDIA_NEXT("Next Track"),
    MEDIA_PREV("Previous Track"),
    OPEN_APP("Open App", needsParam = true, paramHint = "camera, maps, music, browser, clock, calendar, calculator, email, gallery, settings, phone, messages"),
    NAV_HOME("Go Home (Accessibility)"),
    NAV_BACK("Go Back (Accessibility)"),
    NAV_RECENTS("Open Recents (Accessibility)"),
    NAV_NOTIFICATIONS("Open Notifications (Accessibility)"),
    NAV_QUICK_SETTINGS("Quick Settings (Accessibility)"),
    NAV_SCROLL_DOWN("Scroll Down (Accessibility)"),
    NAV_SCROLL_UP("Scroll Up (Accessibility)"),
    PANEL_WIFI("Open Wi-Fi Panel"),
    PANEL_INTERNET("Open Internet Panel"),
    PANEL_BLUETOOTH("Open Bluetooth Settings"),
    PANEL_SOUND("Open Sound Settings"),
    PANEL_DISPLAY("Open Display Settings"),
    SET_TIMER("Set Timer (Minutes)", needsParam = true, paramHint = "e.g. 5")
}

data class RoutineAction(
    val type: RoutineActionType,
    val param: String = ""
) {
    fun summary(): String =
        if (type.needsParam && param.isNotBlank()) "${type.displayName.substringBefore(" (")}: $param"
        else type.displayName.substringBefore(" (")
}

object RoutineActionsCodec {
    fun encode(actions: List<RoutineAction>): String {
        val array = JSONArray()
        actions.forEach { action ->
            val obj = JSONObject()
            obj.put("type", action.type.name)
            obj.put("param", action.param)
            array.put(obj)
        }
        return array.toString()
    }

    fun decode(json: String): List<RoutineAction> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val typeName = obj.optString("type")
                    val type = RoutineActionType.entries.firstOrNull { it.name == typeName } ?: continue
                    val param = obj.optString("param", "")
                    add(RoutineAction(type, param))
                }
            }
        }.getOrDefault(emptyList())
    }
}
