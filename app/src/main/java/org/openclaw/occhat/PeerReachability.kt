package org.openclaw.occhat

import java.net.InetSocketAddress
import java.net.Socket

object PeerReachability {
    fun probe(host: String, port: Int, timeoutMs: Int = 3_000): Result<Unit> = runCatching {
        if (host.endsWith(".onion", ignoreCase = true)) TorSocket.open(host, port, timeoutMs).use { } else
            Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
    }
}
