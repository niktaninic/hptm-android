package cloud.nikt.hptm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cloud.nikt.hptm.server.Account

/** after the phone boots (and after an app update) listening for panel commands comes back. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val a = Account(ctx)
        if (a.paired && a.listen) MockService.listen(ctx)
    }
}
