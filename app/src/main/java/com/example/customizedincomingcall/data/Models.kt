package com.example.customizedincomingcall.data

import org.json.JSONArray
import org.json.JSONObject

enum class TriggerType { COUNTDOWN, ONCE, REPEAT }
enum class RecordType { ANSWERED, MISSED, REJECTED, SKIPPED }

data class CallerProfile(
    val id: String = "",
    val name: String = "",
    val number: String = "",
    val avatarUri: String? = null,
    val tint: Int = -1,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("number", number)
        put("avatarUri", avatarUri ?: "")
        put("tint", tint)
    }

    companion object {
        fun fromJson(o: JSONObject) = CallerProfile(
            id = o.optString("id"),
            name = o.optString("name"),
            number = o.optString("number"),
            avatarUri = o.optString("avatarUri").ifEmpty { null },
            tint = o.optInt("tint", -1),
        )
    }
}

data class Schedule(
    val id: String = "",
    val profileId: String = "",
    val triggerType: TriggerType = TriggerType.ONCE,
    val triggerAtMillis: Long = 0L,
    val repeatDays: Set<Int> = emptySet(),
    val enabled: Boolean = true,
    val label: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("profileId", profileId)
        put("triggerType", triggerType.name)
        put("triggerAtMillis", triggerAtMillis)
        put("repeatDays", JSONArray().apply { repeatDays.sorted().forEach { put(it) } })
        put("enabled", enabled)
        put("label", label)
    }

    companion object {
        fun fromJson(o: JSONObject) = Schedule(
            id = o.optString("id"),
            profileId = o.optString("profileId"),
            triggerType = runCatching { TriggerType.valueOf(o.optString("triggerType", "ONCE")) }
                .getOrDefault(TriggerType.ONCE),
            triggerAtMillis = o.optLong("triggerAtMillis"),
            repeatDays = o.optJSONArray("repeatDays")?.let { arr ->
                (0 until arr.length()).map { arr.optInt(it) }.toSet()
            } ?: emptySet(),
            enabled = o.optBoolean("enabled", true),
            label = o.optString("label"),
        )
    }
}

data class CallRecord(
    val id: String = "",
    val name: String = "",
    val number: String = "",
    val timestamp: Long = 0L,
    val durationSeconds: Long = 0L,
    val type: RecordType = RecordType.MISSED,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("number", number)
        put("timestamp", timestamp)
        put("durationSeconds", durationSeconds)
        put("type", type.name)
    }

    companion object {
        fun fromJson(o: JSONObject) = CallRecord(
            id = o.optString("id"),
            name = o.optString("name"),
            number = o.optString("number"),
            timestamp = o.optLong("timestamp"),
            durationSeconds = o.optLong("durationSeconds"),
            type = runCatching { RecordType.valueOf(o.optString("type", "MISSED")) }
                .getOrDefault(RecordType.MISSED),
        )
    }
}

data class AppSettings(
    val ringtoneUri: String? = null,
    val ringDurationSeconds: Int = 60,
    val defaultProfileId: String = "boss",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("ringtoneUri", ringtoneUri ?: "")
        put("ringDurationSeconds", ringDurationSeconds)
        put("defaultProfileId", defaultProfileId)
    }

    companion object {
        fun fromJson(o: JSONObject) = AppSettings(
            ringtoneUri = o.optString("ringtoneUri").ifEmpty { null },
            ringDurationSeconds = o.optInt("ringDurationSeconds", 60).coerceIn(10, 300),
            defaultProfileId = o.optString("defaultProfileId", "boss"),
        )
    }
}
