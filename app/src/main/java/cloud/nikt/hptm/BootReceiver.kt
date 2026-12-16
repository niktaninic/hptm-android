package cloud.nikt.hptm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cloud.nikt.hptm.server.Account

/** po włączeniu telefonu (i po aktualizacji apki) wraca nasłuch poleceń z panelu. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val a = Account(ctx)
        if (a.paired && a.listen) MockService.listen(ctx)
    }
}
