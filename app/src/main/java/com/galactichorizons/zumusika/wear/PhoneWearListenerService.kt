package com.galactichorizons.zumusika.wear

import android.os.Handler
import android.os.Looper
import com.galactichorizons.zumusika.ZunedroidApp
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import java.nio.charset.StandardCharsets

/**
 * Receives remote queue & transport commands from the zumusika Wear OS companion app.
 *
 * All Media3 MediaController calls MUST execute on the main thread; WearableListenerService
 * delivers onMessageReceived() on a background binder thread, so we always post to the main looper.
 */
class PhoneWearListenerService : WearableListenerService() {
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != WatchTransferManager.PATH_CMD) return
        val cmd = String(event.data, StandardCharsets.UTF_8)
        val app = applicationContext as? ZunedroidApp ?: return

        mainHandler.post {
            runCatching {
                val ctrl = app.playerController
                // Ensure the MediaController is connected if the phone UI wasn't in the foreground.
                ctrl.connect()
                when {
                    cmd == "toggle" -> ctrl.togglePlayPause()
                    cmd == "next" -> ctrl.skipNext()
                    cmd == "prev" -> ctrl.skipPrevious()
                    cmd.startsWith("jump:") -> {
                        val idx = cmd.removePrefix("jump:").toIntOrNull() ?: return@runCatching
                        ctrl.skipToQueueIndex(idx)
                    }
                }
            }
        }
    }
}
