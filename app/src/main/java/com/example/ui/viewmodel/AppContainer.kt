package com.example.ui.viewmodel

import android.content.Context
import com.example.R
import com.example.data.repository.CommunityRepository
import com.example.data.repository.FeedRepository
import com.example.data.repository.ThemePreferences
import com.example.data.repository.UserAndSettingsRepository
import com.example.data.repository.WalletRepository
import com.example.data.repository.WorkRepository
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(appContext: Context) {
    val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )
    val userRepo = UserAndSettingsRepository(db)
    val feedRepo = FeedRepository(db)
    val communityRepo = CommunityRepository(db)
    val workRepo = WorkRepository(db)
    val walletRepo = WalletRepository(db)
    val themePreferences = ThemePreferences(appContext)
}
