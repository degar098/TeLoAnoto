package dev.edgardeleonortega.teloanoto

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dev.edgardeleonortega.teloanoto.i18n.AppLocale
import dev.edgardeleonortega.teloanoto.ui.main.StartupAnimation
import dev.edgardeleonortega.teloanoto.ui.navigation.AppNavHost
import dev.edgardeleonortega.teloanoto.ui.theme.TeLoAnotoTheme

class MainActivity : ComponentActivity() {
    /** From a tapped reminder or widget, not opened yet. */
    private var requestedNote by mutableStateOf<String?>(null)

    private var showIntro by mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Launch screen is just the background color, the animated icon takes over right away.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // After rotating, the nav state is already restored.
        if (savedInstanceState == null) requestedNote = noteIdIn(intent)
        // Only when launched from the icon. Reminders go straight to their note.
        showIntro = savedInstanceState == null && intent.action == Intent.ACTION_MAIN && requestedNote == null
        // Navigation also reads deep links from this intent, so another app could jump to any
        // screen with it. Drop it now that we have what we need.
        intent = Intent(this, MainActivity::class.java)
        val appearance = (application as TeLoAnotoApp).container.appearance
        setContent {
            TeLoAnotoTheme(font = appearance.font, textScale = appearance.textSize / 100f) {
                Box {
                    AppNavHost(requestedNote = requestedNote, onRequestHandled = { requestedNote = null })
                    if (showIntro) StartupAnimation(onFinished = { showIntro = false })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        noteIdIn(intent)?.let { requestedNote = it }
    }

    /**
     * Exported activity, so anyone can send this. A malformed id would crash the navigation.
     * Reopening from recents resends the old intent, ignore that too.
     */
    private fun noteIdIn(intent: Intent): String? {
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        return intent.getStringExtra(EXTRA_NOTE_ID)?.takeIf { NoteId.matches(it) }
    }

    companion object {
        private val NoteId = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
        private const val EXTRA_NOTE_ID = "note_id"

        fun openNoteIntent(context: Context, noteId: String): Intent =
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_NOTE_ID, noteId)
    }
}
