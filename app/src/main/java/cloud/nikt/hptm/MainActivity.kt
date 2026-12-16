package cloud.nikt.hptm

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import cloud.nikt.hptm.ui.AppModel
import cloud.nikt.hptm.ui.HptmApp
import cloud.nikt.hptm.ui.HptmTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppModel.init(this)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            AppModel.onLaunch()
            handleLink(intent)
        }
        setContent {
            HptmTheme(AppModel.accent) {
                // Surface sets the text colour (without it a plain Text is black on the dark background)
                Surface(color = MaterialTheme.colorScheme.background) { HptmApp() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    /** hptm://pair?s=...&c=... from the camera (QR code in the panel) */
    private fun handleLink(i: Intent?) {
        val link = i?.data?.toString() ?: return
        if (link.startsWith("hptm://pair")) AppModel.pair(link, Build.MODEL, "${Build.MANUFACTURER} ${Build.MODEL}")
    }
}
