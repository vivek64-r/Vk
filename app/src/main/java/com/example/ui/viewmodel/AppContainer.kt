package com.example.ui.viewmodel

import android.content.Context
import com.example.data.repository.CommunityRepository
import com.example.data.repository.FeedRepository
import com.example.data.repository.SessionStore
import com.example.data.repository.SupabaseRestClient
import com.example.data.repository.ThemePreferences
import com.example.data.repository.UserAndSettingsRepository
import com.example.data.repository.WalletRepository
import com.example.data.repository.WorkRepository

class AppContainer(appContext: Context) {
    val sessionStore = SessionStore(appContext)
    val supabaseClient = SupabaseRestClient(sessionStore)
    val userRepo = UserAndSettingsRepository(supabaseClient)
    val feedRepo = FeedRepository(supabaseClient)
    val communityRepo = CommunityRepository(supabaseClient)
    val workRepo = WorkRepository(supabaseClient)
    val walletRepo = WalletRepository(supabaseClient)
    val themePreferences = ThemePreferences(appContext)
}
