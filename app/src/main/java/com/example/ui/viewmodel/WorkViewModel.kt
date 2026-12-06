package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppTimestamp
import com.example.data.model.CreatorContactStatus
import com.example.data.model.CreatorRecord
import com.example.data.model.PersonalNote
import com.example.data.model.SubmissionReceipt
import com.example.data.model.TargetPeriod
import com.example.data.model.TargetScope
import com.example.data.model.TaskCampaign
import com.example.data.model.TaskCategory
import com.example.data.model.TaskComment
import com.example.data.model.TaskPlatform
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.WorkTarget
import com.example.data.model.WorkTask
import com.example.data.repository.WorkRepository
import com.example.data.repository.extractFirestoreMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WorkViewModel(
    private val workRepo: WorkRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _isAdminMode = MutableStateFlow(false)
    private val _activeTaskForComments = MutableStateFlow<String?>(null)
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    @OptIn(ExperimentalCoroutinesApi::class)
    val campaigns: StateFlow<UiState<List<TaskCampaign>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            workRepo.observeCampaigns(isAdmin).asUiState("Failed to load tasks")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val submissions: StateFlow<UiState<List<TaskSubmission>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            workRepo.observeSubmissions(currentUserId, isAdmin).asUiState("Failed to load task submissions")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val tasks: StateFlow<UiState<List<WorkTask>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            workRepo.observeTasks(currentUserId, isAdmin).asUiState("Failed to load tasks")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val creators: StateFlow<UiState<List<CreatorRecord>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            workRepo.observeCreators(currentUserId, isAdmin).asUiState("Failed to load creators")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val targets: StateFlow<UiState<List<WorkTarget>>> = _isAdminMode
        .flatMapLatest { isAdmin ->
            workRepo.observeTargets(currentUserId, isAdmin).asUiState("Failed to load targets")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    val personalNotes: StateFlow<UiState<List<PersonalNote>>> = workRepo.observePersonalNotes(currentUserId)
        .asUiState("Failed to load personal notes")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeTaskComments: StateFlow<UiState<List<TaskComment>>> = combine(_activeTaskForComments, _isAdminMode) { taskId, isAdmin ->
        taskId to isAdmin
    }.flatMapLatest { (taskId, isAdmin) ->
        if (taskId == null) flowOf(UiState.Success(emptyList()))
        else workRepo.observeTaskComments(taskId, currentUserId, isAdmin)
            .asUiState("Failed to load task remarks")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(0L), UiState.Success(emptyList()))

    fun configureRole(isAdmin: Boolean) {
        _isAdminMode.value = isAdmin
    }

    fun selectTaskForComments(taskId: String?) {
        _activeTaskForComments.value = taskId
    }

    fun updateTaskStatus(taskId: String, status: TaskStatus) {
        viewModelScope.launch {
            workRepo.updateTaskStatusByMember(taskId, status)
                .onSuccess { _events.tryEmit("Task marked ${status.name.replace('_', ' ')}") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not update task")) }
        }
    }

    fun toggleTaskFlags(taskId: String, isSaved: Boolean, isImportant: Boolean) {
        viewModelScope.launch {
            workRepo.toggleTaskFlags(taskId, isSaved, isImportant)
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Failed to update task bookmark")) }
        }
    }

    fun saveOrSubmitTask(
        taskId: String,
        submissionText: String,
        proofs: List<String>,
        asDraft: Boolean,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            workRepo.saveOrSubmitTask(taskId, submissionText, proofs, asDraft)
                .onSuccess {
                    _events.tryEmit(if (asDraft) "Draft saved" else "Work submitted for verification")
                    onDone()
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Submission failed")) }
        }
    }

    fun addTaskComment(task: WorkTask, author: UserProfile, text: String) {
        viewModelScope.launch {
            workRepo.addTaskComment(task, author, text)
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not post remark")) }
        }
    }

    fun addCreator(
        existingCreators: List<CreatorRecord>,
        owner: UserProfile,
        creatorName: String,
        channelName: String,
        channelLink: String,
        category: String,
        notes: String,
        proofImage: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            workRepo.addCreator(existingCreators, owner, creatorName, channelName, channelLink, category, notes, proofImage)
                .onSuccess {
                    _events.tryEmit("Creator registered")
                    onDone()
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not add creator")) }
        }
    }

    fun updateCreatorProgress(
        creatorId: String,
        status: CreatorContactStatus,
        notes: String,
        proofImage: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            workRepo.updateCreatorProgress(creatorId, status, notes, proofImage)
                .onSuccess {
                    _events.tryEmit("Creator status updated")
                    onDone()
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Update failed")) }
        }
    }

    fun savePersonalNote(title: String, content: String, done: Boolean, noteId: String? = null, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            workRepo.savePersonalNote(currentUserId, title, content, done, noteId)
                .onSuccess {
                    _events.tryEmit("Note saved")
                    onDone()
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not save note")) }
        }
    }

    fun deletePersonalNote(noteId: String) {
        viewModelScope.launch {
            workRepo.deletePersonalNote(currentUserId, noteId)
                .onSuccess { _events.tryEmit("Note deleted") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Delete failed")) }
        }
    }

    // --- ADMIN ACTIONS ---

    fun adminAssignTasks(
        adminActor: UserProfile,
        assignees: List<UserProfile>,
        title: String,
        instructions: String,
        priority: TaskPriority,
        deadlineAt: AppTimestamp,
        rewardAmount: Long,
        attachmentData: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            workRepo.adminAssignTasks(adminActor, assignees, title, instructions, priority, deadlineAt, rewardAmount, attachmentData)
                .onSuccess {
                    _events.tryEmit("Assigned task to ${assignees.size} member(s)")
                    onDone()
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Failed to assign task")) }
        }
    }

    fun adminVerifyTask(
        adminActor: UserProfile,
        task: WorkTask,
        approve: Boolean,
        remarks: String,
        rejectionReason: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            workRepo.adminVerifyTask(adminActor, task, approve, remarks, rejectionReason)
                .onSuccess {
                    _events.tryEmit(if (approve) "Task ${task.taskCode} approved!" else "Task ${task.taskCode} rejected")
                    onDone()
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Verification failed")) }
        }
    }

    fun adminCancelTask(adminActor: UserProfile, task: WorkTask) {
        viewModelScope.launch {
            workRepo.adminCancelTask(adminActor, task)
                .onSuccess { _events.tryEmit("Task ${task.taskCode} cancelled") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Cancel failed")) }
        }
    }

    fun adminVerifyCreator(creatorId: String, verified: Boolean) {
        viewModelScope.launch {
            workRepo.adminVerifyCreator(creatorId, verified)
                .onSuccess { _events.tryEmit(if (verified) "Creator verified" else "Verification removed") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Update failed")) }
        }
    }

    fun adminSaveTarget(
        adminActor: UserProfile,
        member: UserProfile,
        title: String,
        period: TargetPeriod,
        scope: TargetScope,
        targetValue: Long,
        achievedValue: Long,
        bonusAmount: Long,
        deadlineAt: AppTimestamp,
        existingTargetId: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            workRepo.adminSaveTarget(adminActor, member, title, period, scope, targetValue, achievedValue, bonusAmount, deadlineAt, existingTargetId)
                .onSuccess {
                    _events.tryEmit("Target saved for ${member.memberCode}")
                    onDone()
                }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not save target")) }
        }
    }

    // --- ADVANCED CREATOR TASK CAMPAIGNS & SUBMISSIONS ---

    fun submitCampaignLink(
        campaign: TaskCampaign,
        rawLink: String,
        onSubmitted: (SubmissionReceipt) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                workRepo.submitCampaignLink(campaign, rawLink)
                    .onSuccess { receipt ->
                        _events.tryEmit("Submitted ${receipt.submissionCode} · 05:00:00 timer started")
                        onSubmitted(receipt)
                    }
                    .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Submission failed")) }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun submitDirectTask(
        platform: TaskPlatform,
        category: TaskCategory,
        selectedCampaign: TaskCampaign?,
        rawLink: String,
        onSubmitted: (SubmissionReceipt) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                workRepo.submitDirectTask(platform, category, selectedCampaign, rawLink)
                    .onSuccess { receipt ->
                        _events.tryEmit("Submitted ${receipt.submissionCode} · 05:00:00 timer started")
                        onSubmitted(receipt)
                    }
                    .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Submission failed")) }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun claimSubmissionReward(submission: TaskSubmission) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                workRepo.claimSubmissionReward(submission.id)
                    .onSuccess { reward ->
                        _events.tryEmit("₹$reward credited to your Wallet (${submission.submissionCode})!")
                    }
                    .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Unable to claim reward")) }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun claimReferralCode(code: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                workRepo.claimReferralCode(code)
                    .onSuccess { linked ->
                        _events.tryEmit("Referral code $linked applied!")
                        onDone()
                    }
                    .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not apply referral code")) }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateCreatorSocialLinks(
        instagramHandle: String?,
        youtubeUrl: String?,
        facebookUrl: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                workRepo.updateCreatorSocialLinks(currentUserId, instagramHandle, youtubeUrl, facebookUrl)
                    .onSuccess {
                        _events.tryEmit("Social links saved!")
                        onDone()
                    }
                    .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not update social links")) }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun adminSaveCampaign(
        adminActor: UserProfile,
        platform: TaskPlatform,
        category: TaskCategory,
        title: String,
        instructions: String,
        videoUrl: String?,
        rewardAmount: Long,
        useFollowerChart: Boolean,
        enabled: Boolean,
        deadlineAt: AppTimestamp?,
        existingCampaignId: String? = null,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                workRepo.adminSaveCampaign(
                    adminActor, platform, category, title, instructions, videoUrl,
                    rewardAmount, useFollowerChart, enabled, deadlineAt, existingCampaignId
                )
                    .onSuccess {
                        _events.tryEmit(if (existingCampaignId == null) "New ${platform.displayName} task published!" else "Task updated!")
                        onDone()
                    }
                    .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Failed to save task")) }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun adminToggleCampaignEnabled(adminActor: UserProfile, campaign: TaskCampaign, enabled: Boolean) {
        viewModelScope.launch {
            workRepo.adminToggleCampaignEnabled(adminActor, campaign, enabled)
                .onSuccess { _events.tryEmit("${campaign.campaignCode} ${if (enabled) "enabled" else "paused"}") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not update status")) }
        }
    }

    fun adminDeleteCampaign(adminActor: UserProfile, campaign: TaskCampaign) {
        viewModelScope.launch {
            workRepo.adminDeleteCampaign(adminActor, campaign)
                .onSuccess { _events.tryEmit("Deleted ${campaign.campaignCode}") }
                .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not delete task")) }
        }
    }

    fun adminReviewSubmission(
        submission: TaskSubmission,
        approve: Boolean,
        finalReward: Long?,
        remarks: String,
        rejectionReason: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                workRepo.adminReviewSubmission(submission.id, approve, finalReward, remarks, rejectionReason)
                    .onSuccess {
                        _events.tryEmit(
                            if (approve) "Approved ${submission.submissionCode} (₹${finalReward ?: submission.calculatedReward} ready to claim)"
                            else "Rejected ${submission.submissionCode}"
                        )
                        onDone()
                    }
                    .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Review action failed")) }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun adminVerifyFollowers(targetMemberCode: String, targetUid: String, followers: Long, verified: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                workRepo.adminVerifyMemberFollowers(targetUid, followers, verified)
                    .onSuccess {
                        _events.tryEmit("Updated followers for $targetMemberCode ($followers)")
                        onDone()
                    }
                    .onFailure { _events.tryEmit(extractFirestoreMessage(it, "Could not verify followers")) }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
