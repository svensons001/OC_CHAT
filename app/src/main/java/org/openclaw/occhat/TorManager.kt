package org.openclaw.occhat

import android.content.Context
import android.content.ComponentName
import android.content.ServiceConnection
import android.content.Intent
import android.os.IBinder
import java.io.File
import java.util.concurrent.TimeUnit

/** Owns the app-private Tor configuration and stable v3 onion service. */
object TorManager {
    const val SOCKS_PORT = 9050
    private const val ONION_PORT = ChatService.PORT
    private const val MAX_WAIT_MS = 120_000L
    @Volatile private var bound = false
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit
        override fun onServiceDisconnected(name: ComponentName?) { bound = false }
    }

    fun start(context: Context) {
        val app = context.applicationContext
        writeTorrc(app)
        if (!bound) {
            val intent = Intent().setComponent(ComponentName(app, "org.torproject.jni.TorService"))
            bound = app.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }
    }

    fun stop(context: Context) {
        if (bound) {
            runCatching { context.applicationContext.unbindService(connection) }
            bound = false
        }
    }

    fun waitForOnionAddress(context: Context, timeoutMs: Long = MAX_WAIT_MS): String? {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        val hostname = File(hiddenServiceDir(context), "hostname")
        while (System.nanoTime() < deadline) {
            val value = hostname.takeIf { it.isFile }?.readText()?.trim()
            if (!value.isNullOrBlank() && value.endsWith(".onion")) return value
            Thread.sleep(500)
        }
        return null
    }

    fun onionAddress(context: Context): String? = File(hiddenServiceDir(context), "hostname")
        .takeIf { it.isFile }?.readText()?.trim()?.takeIf { it.endsWith(".onion") }

    private fun hiddenServiceDir(context: Context) = File(context.filesDir, "tor-hidden-service")

    private fun writeTorrc(context: Context) {
        val hidden = hiddenServiceDir(context)
        hidden.mkdirs()
        require(hidden.setReadable(true, true) && hidden.setWritable(true, true) && hidden.setExecutable(true, true))
        // Keep this path identical to Guardian's TorService.getTorrc() without
        // loading TorService/libtor.so into the main ChatService process.
        val torrc = File(context.getDir("TorService", Context.MODE_PRIVATE), "torrc")
        torrc.parentFile?.mkdirs()
        torrc.writeText(
            "SocksPort 127.0.0.1:$SOCKS_PORT\n" +
                "HiddenServiceDir ${hidden.absolutePath}\n" +
                "HiddenServicePort $ONION_PORT 127.0.0.1:$ONION_PORT\n"
        )
    }
}
