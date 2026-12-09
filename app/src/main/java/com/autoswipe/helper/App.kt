package com.autoswipe.helper

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.os.Process
import com.autoswipe.helper.ui.MainActivity
import com.autoswipe.helper.util.LogUtil
import kotlin.system.exitProcess

/** 应用入口，负责未捕获异常后的进程恢复。 */
class App : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        LogUtil.isDebugEnabled = true
        installCrashRecovery()
        LogUtil.d("AutoSwipeHelper application initialized")
    }

    private fun installCrashRecovery() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            LogUtil.e("Uncaught exception; scheduling application restart", throwable)
            runCatching { scheduleRestart() }

            val handled = runCatching { previousHandler?.uncaughtException(thread, throwable) }
            if (previousHandler == null || handled.isFailure) {
                Process.killProcess(Process.myPid())
                exitProcess(1)
            }
        }
    }

    private fun scheduleRestart() {
        val restartIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra(EXTRA_RECOVERED_FROM_CRASH, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            restartIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val alarmManager = getSystemService(AlarmManager::class.java)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + 500L,
            pendingIntent,
        )
    }

    companion object {
        const val EXTRA_RECOVERED_FROM_CRASH = "RECOVERED_FROM_CRASH"

        @Volatile
        private var instance: App? = null

        fun getInstance(): App {
            return instance ?: throw IllegalStateException("App not initialized")
        }
    }
}
