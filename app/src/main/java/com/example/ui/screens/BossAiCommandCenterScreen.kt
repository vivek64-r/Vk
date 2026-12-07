package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppSettings
import com.example.data.model.BossRequest
import com.example.data.model.Conversation
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VipViolet
import com.example.ui.viewmodel.BossControlViewModel
import java.util.Locale

private val BOSS_QUICK_COMMANDS = listOf(
    "Aaj ka complete business report batao",
    "किस प्लेटफॉर्म पर सबसे ज्यादा टास्क हो रहे हैं?",
    "Show all pending complaints and withdrawals",
    "Find the most common task rejection reason",
    "Remind me tomorrow at 11 AM to check pending withdrawals"
)

@Composable
fun BossAiCommandCenterScreen(
    adminUser: UserProfile,
    settings: AppSettings,
    users: List<UserProfile>,
    submissions: List<TaskSubmission>,
    transactions: List<WalletTransaction>,
    withdrawals: List<WithdrawalRequest>,
    bossRequests: List<BossRequest>,
    conversations: List<Conversation>,
    bossControlViewModel: BossControlViewModel
) {
    val context = LocalContext.current
    val history by bossControlViewModel.commandHistory.collectAsStateWithLifecycle()
    val isRunning by bossControlViewModel.isRunningBossCommand.collectAsStateWithLifecycle()
    val pendingProposal by bossControlViewModel.pendingActionProposal.collectAsStateWithLifecycle()
    val lastSpokenReply by bossControlViewModel.lastSpokenReply.collectAsStateWithLifecycle()
    val actionLogs by bossControlViewModel.aiActionLogs.collectAsStateWithLifecycle()

    var commandText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf<String?>(null) }
    var ttsEnabled by remember { mutableStateOf(true) }
    var showLogsTab by remember { mutableStateOf(false) }

    // TextToSpeech for Hindi/English spoken Boss replies
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        TextToSpeech(context) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
    }

    fun speakText(text: String) {
        if (!ttsEnabled || !ttsReady || text.isBlank()) return
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        val targetLocale = if (hasDevanagari) Locale("hi", "IN") else Locale("en", "IN")
        val res = tts.setLanguage(targetLocale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.ENGLISH)
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "boss_reply_${System.currentTimeMillis()}")
    }

    LaunchedEffect(lastSpokenReply) {
        lastSpokenReply?.second?.let { speakText(it) }
    }

    // SpeechRecognizer for Boss Voice Commands
    val recognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recognizer?.destroy() }
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    fun startVoiceListening() {
        val sr = recognizer
        if (sr == null) {
            voiceStatus = "Voice recognition is unavailable on this device. Type your command below."
            return
        }
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                voiceStatus = "Listening (Hindi / English)..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }
            override fun onError(error: Int) {
                isListening = false
                voiceStatus = "Could not capture voice (code $error). Edit or try again."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull().orEmpty().trim()
                if (transcript.isNotBlank()) {
                    commandText = transcript
                    voiceStatus = "Captured! Review transcript or tap Send."
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) commandText = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching { sr.startListening(intent) }.onFailure {
            isListening = false
            voiceStatus = "Microphone unavailable: ${it.message}"
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceListening()
        else voiceStatus = "Microphone permission denied. You can still type Boss commands below."
    }

    fun submitCommand(text: String) {
        val clean = text.trim()
        if (clean.isBlank() || isRunning) return
        commandText = ""
        voiceStatus = null
        bossControlViewModel.executeBossCommand(
            commandText = clean,
            adminUser = adminUser,
            settings = settings,
            users = users,
            submissions = submissions,
            transactions = transactions,
            withdrawals = withdrawals,
            bossRequests = bossRequests,
            conversations = conversations,
            speakReply = ttsEnabled
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header & Voice/TTS Toggle
        SectionCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = VipViolet)
                    Column {
                        Text("Boss AI Assistant & Voice", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Real-data analytics · Hindi/English Voice + TTS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(
                    onClick = {
                        ttsEnabled = !ttsEnabled
                        if (!ttsEnabled) runCatching { tts.stop() }
                    },
                    modifier = Modifier.testTag("boss_ai_tts_toggle")
                ) {
                    Icon(
                        imageVector = if (ttsEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = if (ttsEnabled) "Mute voice reply" else "Enable voice reply",
                        tint = if (ttsEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !showLogsTab, onClick = { showLogsTab = false }, label = { Text("Command Studio") })
                FilterChip(selected = showLogsTab, onClick = { showLogsTab = true }, label = { Text("Action Audit Log (${actionLogs.size})") })
            }
        }

        if (!showLogsTab) {
            // Quick Command Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BOSS_QUICK_COMMANDS.forEachIndexed { idx, prompt ->
                    FilterChip(
                        selected = false,
                        onClick = { submitCommand(prompt) },
                        label = { Text(prompt, maxLines = 1) },
                        modifier = Modifier.testTag("boss_quick_cmd_$idx")
                    )
                }
            }

            // Results Feed
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isRunning) {
                    item {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Analyzing live Yteem data...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                if (history.isEmpty() && !isRunning) {
                    item {
                        EmptyStateView(
                            title = "Ask Boss AI Anything",
                            subtitle = "Speak or type in Hindi, Hinglish, or English. Ask for platform performance, pending withdrawals, top rejection reasons, or propose settings updates (always confirmed before execution)."
                        )
                    }
                } else {
                    items(history, key = { it.id }) { turn ->
                        SectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Boss: ${turn.commandText}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = { speakText(turn.response.spokenText) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Replay voice reply", modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(turn.response.replyText, style = MaterialTheme.typography.bodyMedium)
                            if (turn.response.highlights.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    turn.response.highlights.forEach { h ->
                                        StatusPill(label = h, tone = BadgeTone.INFO)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Voice Status + Command Input Bar
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!voiceStatus.isNullOrBlank()) {
                        Text(voiceStatus!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                if (isListening) {
                                    runCatching { recognizer?.stopListening() }
                                    isListening = false
                                } else {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) startVoiceListening()
                                    else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.testTag("boss_voice_mic_btn")
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = if (isListening) "Stop listening" else "Speak Boss command",
                                tint = if (isListening) StatusError else VipViolet
                            )
                        }
                        OutlinedTextField(
                            value = commandText,
                            onValueChange = { commandText = it },
                            placeholder = { Text("Speak or type Boss command (Hindi/English)...") },
                            maxLines = 3,
                            modifier = Modifier.weight(1f).testTag("boss_command_input")
                        )
                        IconButton(
                            onClick = { submitCommand(commandText) },
                            enabled = commandText.isNotBlank() && !isRunning,
                            modifier = Modifier.testTag("boss_command_send_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Run Boss command", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (actionLogs.isEmpty()) {
                    item {
                        EmptyStateView("No AI Action Logs Yet", "All Boss AI queries and confirmed sensitive actions are audited here.")
                    }
                } else {
                    items(actionLogs, key = { it.id }) { log ->
                        SectionCard(contentPadding = PaddingValues(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${log.adminName} · ${log.actionType}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                StatusPill(
                                    label = if (log.confirmed) "CONFIRMED" else "CANCELLED",
                                    tone = if (log.confirmed) BadgeTone.SUCCESS else BadgeTone.WARNING
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("Cmd: ${log.commandText}", style = MaterialTheme.typography.bodySmall)
                            if (log.resultSummary.isNotBlank()) {
                                Text(log.resultSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(formatTimestamp(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    // Mandatory Confirmation Dialog for Sensitive Boss AI Actions (Feature 12)
    pendingProposal?.let { (_, proposal) ->
        AlertDialog(
            onDismissRequest = { bossControlViewModel.dismissPendingProposal() },
            icon = { Icon(Icons.Filled.Security, contentDescription = null, tint = StatusWarning) },
            title = { Text(proposal.title.ifBlank { "Confirm Boss AI Action" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = StatusWarning.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "Safety Gate: Review exact change before applying. Voice/AI never alters live records without your explicit confirmation.",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text("Action: ${proposal.actionType}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    if (proposal.targetDescription.isNotBlank()) {
                        Text("Target: ${proposal.targetDescription}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (proposal.changePreview.isNotBlank()) {
                        Text("Preview: ${proposal.changePreview}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { bossControlViewModel.confirmPendingProposal(adminUser, settings) },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                    modifier = Modifier.testTag("boss_action_confirm_btn")
                ) {
                    Text("Confirm & Execute")
                }
            },
            dismissButton = {
                TextButton(onClick = { bossControlViewModel.dismissPendingProposal() }) {
                    Text("Cancel")
                }
            }
        )
    }
}
