package org.openclaw.occhat

import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket

/** Minimal SOCKS5 CONNECT client. Onion hostnames are sent to Tor, never resolved locally. */
object TorSocket {
    fun open(host: String, port: Int, timeoutMs: Int = 10_000): Socket {
        require(host.endsWith(".onion", ignoreCase = true)) { "TorSocket requires a .onion hostname" }
        require(host.length <= 255 && host.none { it.isWhitespace() || it == '/' || it == '\\' }) { "invalid onion hostname" }
        require(port in 1..65535) { "invalid port" }
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress("127.0.0.1", TorManager.SOCKS_PORT), timeoutMs)
            socket.soTimeout = timeoutMs
            val input = DataInputStream(socket.getInputStream())
            val output = DataOutputStream(socket.getOutputStream())
            output.write(byteArrayOf(0x05, 0x01, 0x00))
            require(input.readUnsignedByte() == 0x05 && input.readUnsignedByte() == 0x00) { "Tor SOCKS authentication rejected" }
            val hostBytes = host.toByteArray(Charsets.US_ASCII)
            output.writeByte(0x05); output.writeByte(0x01); output.writeByte(0x00); output.writeByte(0x03)
            output.writeByte(hostBytes.size); output.write(hostBytes); output.writeShort(port); output.flush()
            require(input.readUnsignedByte() == 0x05) { "invalid Tor SOCKS response" }
            val reply = input.readUnsignedByte(); input.readUnsignedByte()
            when (input.readUnsignedByte()) {
                0x01 -> input.skipBytes(4)
                0x03 -> input.skipBytes(input.readUnsignedByte())
                0x04 -> input.skipBytes(16)
                else -> error("invalid Tor SOCKS address type")
            }
            input.readUnsignedShort()
            require(reply == 0x00) { "Tor SOCKS CONNECT failed: $reply" }
            return socket
        } catch (failure: Throwable) {
            socket.close()
            throw failure
        }
    }
}
