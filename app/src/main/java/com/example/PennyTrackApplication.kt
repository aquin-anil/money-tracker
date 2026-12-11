package com.example

import android.app.Application
import com.example.data.local.PennyTrackDatabase
import com.example.data.local.PreferencesManager
import com.example.data.repository.PennyTrackRepository

class PennyTrackApplication : Application() {
    val database: PennyTrackDatabase by lazy { PennyTrackDatabase.getInstance(this) }
    val repository: PennyTrackRepository by lazy { PennyTrackRepository(database) }
    val preferencesManager: PreferencesManager by lazy { PreferencesManager(this) }
}
