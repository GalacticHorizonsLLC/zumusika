package com.galactichorizons.zumusika.wear

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.galactichorizons.zumusika.ZunedroidApp
import kotlinx.coroutines.launch

/**
 * Appears directly in Android's standard Share sheet as "send to watch" for audio files,
 * forwarding them to the paired Wear OS watch via [WatchTransferManager].
 */
class SendToWatchActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uris = extractUris(intent)
        if (uris.isEmpty()) {
            Toast.makeText(this, "no audio files to send.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        val app = application as ZunedroidApp
        Toast.makeText(this, "sending ${uris.size} item(s) to watch...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            app.watchTransferManager.sendUrisToWatch(uris)
            app.watchTransferManager.status.value?.let { msg ->
                Toast.makeText(this@SendToWatchActivity, msg, Toast.LENGTH_LONG).show()
            }
            finish()
        }
    }

    private fun extractUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list.orEmpty()
            }
            else -> emptyList()
        }
    }
}
