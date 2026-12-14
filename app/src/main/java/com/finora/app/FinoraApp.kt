package com.finora.app

import android.app.Application
import com.finora.app.core.AppController
import com.finora.app.data.PrefsStore
import com.finora.app.net.RealtimeClient
import com.finora.app.net.SupabaseApi
import com.finora.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FinoraApp : Application() {
    lateinit var controller: AppController
        private set

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        controller = AppController(
            scope = scope,
            store = PrefsStore(this),
            api = SupabaseApi(Config.SUPABASE_URL, Config.SUPABASE_ANON_KEY)
        )
        // any change of data / theme / session redraws the home-screen widgets
        controller.onDataChanged = { WidgetUpdater.requestUpdate(this) }
        WidgetUpdater.requestUpdate(this)
        controller.attachRealtime(
            RealtimeClient(
                scope = scope, baseUrl = Config.SUPABASE_URL, anonKey = Config.SUPABASE_ANON_KEY,
                sessionProvider = { controller.ensureSession() },
                onChange = { controller.sync.onRealtimeChange(it) },
                onConnected = { controller.sync.setRealtimeConnected(it) }
            )
        )
    }
}
