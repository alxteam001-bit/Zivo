package com.example

import android.app.Application
import com.example.data.local.SessionPreferences
import com.example.data.remote.SupabaseClient
import com.example.data.repository.ZivoRepository
import com.example.services.ZivoNotificationHelper

class ZivoApp : Application() {
    lateinit var repository: ZivoRepository
        private set

    override fun onCreate() {
        super.onCreate()
        ZivoNotificationHelper.ensureChannel(this)
        val prefs = SessionPreferences(this)
        val client = SupabaseClient(
            baseUrl = BuildConfig.SUPABASE_URL,
            anonKey = BuildConfig.SUPABASE_ANON_KEY
        )
        repository = ZivoRepository(this, client, prefs)
    }
}
