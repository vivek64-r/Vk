package com.example.data.repository

import com.example.data.model.AppTimestamp
import com.example.data.model.BossRequest
import com.example.data.model.BossRequestType
import com.example.data.model.CommHistoryEvent
import com.example.data.model.MeetingBookingResult
import com.example.data.model.MeetingSlot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class BossCommRepository(
    private val client: SupabaseRestClient
) {
    /**
     * Safe member-side observer backed by yteem_get_my_boss_requests() RPC
     * which strictly strips private Admin internal_notes at the database layer.
     */
    fun observeMyRequests(): Flow<List<BossRequest>> = client.observePolling(intervalMs = 5000L) {
        client.requireUid()
        val raw = client.rpc("yteem_get_my_boss_requests", JSONObject(), notifyChange = false)
        if (raw.isBlank()) emptyList()
        else JSONArray(raw).mapObjects { it.toBossRequest() }
    }

    /**
     * Admin-only full Boss Communication Center feed (enforced by RLS).
     */
    fun observeAllRequests(): Flow<List<BossRequest>> = client.observePolling(intervalMs = 4500L) {
        client.requireUid()
        client.select("yteem_boss_requests", listOf("order" to "created_at.desc"))
            .mapObjects { it.toBossRequest() }
    }

    fun observeCommHistory(memberUid: String?, isAdmin: Boolean): Flow<List<CommHistoryEvent>> =
        client.observePolling(intervalMs = 6000L) {
            client.requireUid()
            val params = mutableListOf("order" to "created_at.desc", "limit" to "150")
            if (!isAdmin && !memberUid.isNullOrBlank()) {
                params.add("member_uid" to "eq.$memberUid")
            }
            client.select("yteem_comm_history", params)
                .mapObjects { it.toCommHistoryEvent() }
        }

    suspend fun fetchAvailableMeetingSlots(dateIsoIst: String?): Result<List<MeetingSlot>> = try {
        client.requireUid()
        val params = JSONObject().apply {
            if (!dateIsoIst.isNullOrBlank()) put("p_date_ist", dateIsoIst)
        }
        val raw = client.rpc("yteem_get_available_meeting_slots", params, notifyChange = false)
        val arr = if (raw.isBlank()) JSONArray() else JSONArray(raw)
        Result.success(parseMeetingSlots(arr))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "yteem_get_available_meeting_slots")
        Result.failure(e)
    }

    suspend fun createBossRequest(
        type: BossRequestType,
        category: String = "",
        description: String,
        relatedRefId: String? = null,
        attachmentData: String? = null,
        preferredTimeIso: String? = null
    ): Result<Pair<String, String>> = try {
        client.requireUid()
        val raw = client.rpc(
            "yteem_create_boss_request",
            JSONObject().apply {
                put("p_request_type", type.name)
                put("p_category", category.trim())
                put("p_description", description.trim())
                if (!relatedRefId.isNullOrBlank()) put("p_related_ref_id", relatedRefId.trim())
                if (!attachmentData.isNullOrBlank()) put("p_attachment_data", attachmentData)
                if (!preferredTimeIso.isNullOrBlank()) put("p_preferred_time", preferredTimeIso)
            }
        )
        val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
        Result.success(
            json.optString("id", "") to json.optString("request_code", "REQ")
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_create_boss_request")
        Result.failure(e)
    }

    suspend fun bookBossMeeting(
        reason: String,
        preferredStartIso: String,
        relatedRefId: String? = null
    ): Result<MeetingBookingResult> = try {
        client.requireUid()
        val raw = client.rpc(
            "yteem_book_boss_meeting",
            JSONObject().apply {
                put("p_reason", reason.trim())
                put("p_preferred_start", preferredStartIso)
                if (!relatedRefId.isNullOrBlank()) put("p_related_ref_id", relatedRefId.trim())
            }
        )
        val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
        val booked = json.optBoolean("booked", false)
        val suggestions = json.optJSONArray("suggested_slots")?.let { parseMeetingSlots(it) } ?: emptyList()
        Result.success(
            MeetingBookingResult(
                booked = booked,
                requestCode = json.optString("request_code", ""),
                requestId = json.optString("id", ""),
                scheduledStartIso = json.optString("scheduled_start_iso", ""),
                scheduledEndIso = json.optString("scheduled_end_iso", ""),
                message = json.optString("message", if (booked) "Meeting confirmed." else "Slot unavailable."),
                suggestedSlots = suggestions
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "yteem_book_boss_meeting")
        Result.failure(e)
    }

    suspend fun adminUpdateBossRequest(
        requestId: String,
        status: String,
        adminReply: String? = null,
        internalNotes: String? = null,
        rescheduledStartIso: String? = null
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_update_boss_request",
            JSONObject().apply {
                put("p_request_id", requestId)
                put("p_status", status)
                if (adminReply != null) put("p_admin_reply", adminReply)
                if (internalNotes != null) put("p_internal_notes", internalNotes)
                if (!rescheduledStartIso.isNullOrBlank()) put("p_rescheduled_start", rescheduledStartIso)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_admin_update_boss_request")
        Result.failure(e)
    }

    suspend fun adminUpdateBossAvailability(
        startTimeHm: String,
        endTimeHm: String,
        durationMins: Int,
        bufferMins: Int,
        callsEnabled: Boolean
    ): Result<Unit> = try {
        client.requireUid()
        client.rpc(
            "yteem_admin_update_boss_availability",
            JSONObject().apply {
                put("p_start_time", startTimeHm.trim())
                put("p_end_time", endTimeHm.trim())
                put("p_duration_mins", durationMins)
                put("p_buffer_mins", bufferMins)
                put("p_calls_enabled", callsEnabled)
            }
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "yteem_admin_update_boss_availability")
        Result.failure(e)
    }

    private fun parseMeetingSlots(arr: JSONArray): List<MeetingSlot> {
        val list = mutableListOf<MeetingSlot>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val startIso = obj.optString("start_iso", "")
            val endIso = obj.optString("end_iso", "")
            val label = obj.optString("display_label", "")
            val startMs = AppTimestamp.parseIso(startIso)?.toDate()?.time ?: 0L
            val endMs = AppTimestamp.parseIso(endIso)?.toDate()?.time ?: 0L
            if (startIso.isNotBlank() && endIso.isNotBlank()) {
                list.add(
                    MeetingSlot(
                        startIso = startIso,
                        endIso = endIso,
                        displayLabel = label,
                        startMillis = startMs,
                        endMillis = endMs
                    )
                )
            }
        }
        return list
    }
}
