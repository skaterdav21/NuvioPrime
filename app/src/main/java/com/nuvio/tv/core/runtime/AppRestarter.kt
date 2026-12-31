package com.nuvio.tv.core.runtime

import android.content.Context
import android.content.Intent
import android.os.Process
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.system.exitProcess

@Singleton
class AppRestarter @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    /**
     * Opens the app afresh. The new start is asked for while the app is still on screen: one left to an alarm after it
     * closed is held back by newer Androids, which showed "Select a Home app" instead (Dec 31).
     */
    fun restart(): Boolean {
        val packages = context.packageManager
        val component = (packages.getLaunchIntentForPackage(context.packageName) ?: packages.getLeanbackLaunchIntentForPackage(context.packageName))
            ?.component ?: return false
        context.startActivity(Intent.makeRestartActivityTask(component))
        Process.killProcess(Process.myPid())
        exitProcess(0)
    }
}
