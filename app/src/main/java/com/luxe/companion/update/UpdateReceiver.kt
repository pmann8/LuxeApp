package com.luxe.companion.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import com.luxe.companion.MainActivity

/**
 * The installer's result, and the "app replaced" broadcast after a self-update. On success Android
 * has already killed the old process; the dock comes back because the app is the home app, and
 * this receiver also asks for the activity in case nothing else does.
 */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_MY_PACKAGE_REPLACED -> relaunch(ctx)
            ACTION_STATUS -> when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_SUCCESS -> relaunch(ctx)
                else -> Updater.onInstallFailed(ctx, describe(status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)))
            }
        }
    }

    private fun relaunch(ctx: Context) {
        runCatching {
            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun describe(status: Int, message: String?): String {
        val it = java.util.Locale.getDefault().language.lowercase() == "it"
        return when (status) {
            PackageInstaller.STATUS_FAILURE_CONFLICT ->
                if (message?.contains("UPDATE_INCOMPATIBLE") == true || message?.contains("signatures") == true)
                    if (it) "firma diversa: l'APK non è firmato con la chiave di questa installazione"
                    else "signature mismatch: APK was signed with a different key"
                else if (it) "conflitto con la versione installata" else "conflict with installed version"
            PackageInstaller.STATUS_FAILURE_STORAGE -> if (it) "spazio insufficiente" else "not enough storage"
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> if (it) "APK non compatibile con questo telefono" else "APK incompatible with this device"
            PackageInstaller.STATUS_FAILURE_ABORTED -> if (it) "installazione annullata" else "installation cancelled"
            PackageInstaller.STATUS_FAILURE_BLOCKED -> if (it) "installazione bloccata dal sistema" else "installation blocked by system"
            else -> message?.takeIf { it.isNotBlank() } ?: if (it) "installazione non riuscita" else "installation failed"
        }
    }

    companion object {
        const val ACTION_STATUS = "com.luxe.companion.UPDATE_STATUS"
    }
}
