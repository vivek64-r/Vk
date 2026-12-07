package com.example.ui.viewmodel

import android.content.Context
import com.example.ai.BossAiAssistantService
import com.example.ai.YteemHelperAiService
import com.example.data.repository.BossCommRepository
import com.example.data.repository.BossControlRepository
import com.example.data.repository.CommunityRepository
import com.example.data.repository.FeedRepository
import com.example.data.repository.SessionStore
import com.example.data.repository.SupabaseRestClient
import com.example.data.repository.ThemePreferences
import com.example.data.repository.UserAndSettingsRepository
import com.example.data.repository.WalletRepository
import com.example.data.repository.WorkRepository

class AppContainer private constructor(appContext: Context) {
    val sessionStore = SessionStore(appContext)
    val supabaseClient = SupabaseRestClient(sessionStore)
    val userRepo = UserAndSettingsRepository(supabaseClient)
    val feedRepo = FeedRepository(supabaseClient)
    val communityRepo = CommunityRepository(supabaseClient)
    val bossCommRepo = BossCommRepository(supabaseClient)
    val bossControlRepo = BossControlRepository(supabaseClient)
    val yteemHelperAi = YteemHelperAiService(appContext)
    val bossAiAssistant = BossAiAssistantService(appContext)
    val workRepo = WorkRepository(supabaseClient)
    val walletRepo = WalletRepository(supabaseClient)
    val themePreferences = ThemePreferences(appContext)

    companion object {
        @Volatile
        private var instance: AppContainer? = null

        fun getInstance(context: Context): AppContainer {
            return instance ?: synchronized(this) {
                instance ?: AppContainer(context.applicationContext).also { instance = it }
            }
        }
    }
}
