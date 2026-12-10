package com.example.customizedincomingcall.data

import android.content.Context
import org.json.JSONArray

class AppRepository(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var profiles: List<CallerProfile>
        get() = prefs.getString(KEY_PROFILES, null)?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { CallerProfile.fromJson(arr.getJSONObject(it)) }
            }.getOrDefault(defaultProfiles())
        } ?: defaultProfiles()
        set(value) = prefs.edit().putString(
            KEY_PROFILES,
            JSONArray().apply { value.forEach { put(it.toJson()) } }.toString()
        ).apply()

    var schedules: List<Schedule>
        get() = prefs.getString(KEY_SCHEDULES, null)?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { Schedule.fromJson(arr.getJSONObject(it)) }
            }.getOrDefault(emptyList())
        } ?: emptyList()
        set(value) = prefs.edit().putString(
            KEY_SCHEDULES,
            JSONArray().apply { value.forEach { put(it.toJson()) } }.toString()
        ).apply()

    var records: List<CallRecord>
        get() = prefs.getString(KEY_RECORDS, null)?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { CallRecord.fromJson(arr.getJSONObject(it)) }
            }.getOrDefault(emptyList())
        } ?: emptyList()
        set(value) = prefs.edit().putString(
            KEY_RECORDS,
            JSONArray().apply { value.forEach { put(it.toJson()) } }.toString()
        ).apply()

    var settings: AppSettings
        get() = prefs.getString(KEY_SETTINGS, null)?.let { raw ->
            runCatching { AppSettings.fromJson(org.json.JSONObject(raw)) }
                .getOrDefault(AppSettings())
        } ?: AppSettings()
        set(value) = prefs.edit().putString(KEY_SETTINGS, value.toJson().toString()).apply()

    fun addProfile(profile: CallerProfile) {
        profiles = profiles + profile
    }

    fun updateProfile(profile: CallerProfile) {
        profiles = profiles.map { if (it.id == profile.id) profile else it }
    }

    fun deleteProfile(id: String) {
        profiles = profiles.filterNot { it.id == id }
    }

    fun addSchedule(schedule: Schedule) {
        schedules = schedules + schedule
    }

    fun updateSchedule(schedule: Schedule) {
        schedules = schedules.map { if (it.id == schedule.id) schedule else it }
    }

    fun deleteSchedule(id: String) {
        schedules = schedules.filterNot { it.id == id }
    }

    fun addRecord(record: CallRecord) {
        records = listOf(record) + records
    }

    fun clearRecords() {
        records = emptyList()
    }

    companion object {
        private const val PREFS_NAME = "fake_call_prefs"
        private const val KEY_PROFILES = "profiles"
        private const val KEY_SCHEDULES = "schedules"
        private const val KEY_RECORDS = "records"
        private const val KEY_SETTINGS = "settings"

        fun defaultProfiles() = listOf(
            CallerProfile(
                id = "boss",
                name = "王总（公司）",
                number = "138 0000 0001",
                tint = 0xFF3F51B5.toInt(),
            ),
            CallerProfile(
                id = "mom",
                name = "妈",
                number = "139 0000 0002",
                tint = 0xFFE91E63.toInt(),
            ),
            CallerProfile(
                id = "express",
                name = "顺丰快递",
                number = "400 000 0003",
                tint = 0xFFFF9800.toInt(),
            ),
        )
    }
}
