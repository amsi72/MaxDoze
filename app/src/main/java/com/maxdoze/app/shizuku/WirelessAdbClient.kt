package com.maxdoze.app.shizuku

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

/**
 * Minimal, zero-dependency ADB-over-TCP client for local Wireless ADB (`127.0.0.1:<port>`).
 * Supports RSA keypair persistence, ADB AUTH handshake, and single-command shell execution.
 */
object WirelessAdbClient {

    private const val A_CNXN = 0x4e584e43
    private const val A_AUTH = 0x48545541
    private const val A_OPEN = 0x4e45504f
    private const val A_OKAY = 0x59414b4f
    private const val A_CLSE = 0x45534c43
    private const val A_WRTE = 0x45545257

    private const val AUTH_TOKEN = 1
    private const val AUTH_SIGNATURE = 2
    private const val AUTH_RSAPUBLICKEY = 3

    private const val VERSION = 0x01000000
    private const val MAX_DATA = 4096

    @Volatile
    private var cachedKeyPair: KeyPair? = null

    suspend fun testConnection(context: Context, port: Int): Boolean = withContext(Dispatchers.IO) {
        val out = exec(context, port, "echo ok")
        out != null && out.contains("ok")
    }

    suspend fun exec(context: Context, port: Int, command: String): String? = withContext(Dispatchers.IO) {
        val keyPair = getOrCreateKeyPair(context)
        var socket: Socket? = null
        try {
            socket = Socket()
            socket.connect(InetSocketAddress("127.0.0.1", port), 2500)
            socket.soTimeout = 4000

            val input = DataInputStream(socket.getInputStream())
            val output = DataOutputStream(socket.getOutputStream())

            // 1. Send CNXN
            sendPacket(output, A_CNXN, VERSION, MAX_DATA, "host::maxdoze\u0000".toByteArray())

            // 2. Handle AUTH or direct CNXN
            var sentSig = false
            var connected = false
            repeat(5) {
                val msg = readPacket(input) ?: return@withContext null
                when (msg.cmd) {
                    A_CNXN -> {
                        connected = true
                        return@repeat
                    }
                    A_AUTH -> {
                        if (msg.arg0 == AUTH_TOKEN) {
                            if (!sentSig) {
                                sentSig = true
                                val sig = signToken(keyPair, msg.payload)
                                sendPacket(output, A_AUTH, AUTH_SIGNATURE, 0, sig)
                            } else {
                                val pubBytes = encodeAdbPublicKey(keyPair.public as RSAPublicKey)
                                sendPacket(output, A_AUTH, AUTH_RSAPUBLICKEY, 0, pubBytes)
                            }
                        }
                    }
                }
            }
            if (!connected) return@withContext null

            // 3. OPEN shell:<command>
            val localId = 1
            val dest = "shell:$command\u0000".toByteArray()
            sendPacket(output, A_OPEN, localId, 0, dest)

            val result = ByteArrayOutputStream()
            var remoteId = 0
            while (true) {
                val msg = readPacket(input) ?: break
                when (msg.cmd) {
                    A_OKAY -> {
                        if (remoteId == 0) remoteId = msg.arg0
                    }
                    A_WRTE -> {
                        if (msg.payload.isNotEmpty()) result.write(msg.payload)
                        sendPacket(output, A_OKAY, localId, msg.arg0, ByteArray(0))
                    }
                    A_CLSE -> {
                        sendPacket(output, A_CLSE, localId, msg.arg0, ByteArray(0))
                        break
                    }
                }
            }
            result.toString("UTF-8").trim()
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { socket?.close() }
        }
    }

    private data class AdbMessage(val cmd: Int, val arg0: Int, val arg1: Int, val payload: ByteArray)

    private fun sendPacket(out: DataOutputStream, cmd: Int, arg0: Int, arg1: Int, data: ByteArray) {
        var checksum = 0
        for (b in data) checksum += (b.toInt() and 0xFF)
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(cmd)
            putInt(arg0)
            putInt(arg1)
            putInt(data.size)
            putInt(checksum)
            putInt(cmd xor -1)
        }.array()
        out.write(header)
        if (data.isNotEmpty()) out.write(data)
        out.flush()
    }

    private fun readPacket(input: DataInputStream): AdbMessage? {
        val headerBytes = ByteArray(24)
        input.readFully(headerBytes)
        val buf = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = buf.int
        val arg0 = buf.int
        val arg1 = buf.int
        val len = buf.int
        buf.int // checksum
        buf.int // magic
        val payload = if (len > 0 && len <= 65536) {
            ByteArray(len).also { input.readFully(it) }
        } else {
            ByteArray(0)
        }
        return AdbMessage(cmd, arg0, arg1, payload)
    }

    private fun getOrCreateKeyPair(context: Context): KeyPair {
        cachedKeyPair?.let { return it }
        val dir = context.applicationContext.filesDir
        val privFile = File(dir, "adb_key_priv.der")
        val pubFile = File(dir, "adb_key_pub.der")
        if (privFile.exists() && pubFile.exists()) {
            runCatching {
                val kf = KeyFactory.getInstance("RSA")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privFile.readBytes()))
                val pub = kf.generatePublic(X509EncodedKeySpec(pubFile.readBytes()))
                return KeyPair(pub, priv).also { cachedKeyPair = it }
            }
        }
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048)
        val pair = kpg.generateKeyPair()
        runCatching {
            privFile.writeBytes(pair.private.encoded)
            pubFile.writeBytes(pair.public.encoded)
        }
        cachedKeyPair = pair
        return pair
    }

    private fun signToken(keyPair: KeyPair, token: ByteArray): ByteArray {
        val sig = Signature.getInstance("SHA1withRSA")
        sig.initSign(keyPair.private)
        sig.update(token)
        return sig.sign()
    }

    private fun encodeAdbPublicKey(pubKey: RSAPublicKey): ByteArray {
        val keySizeWords = 64 // 2048 bits / 32
        val r32 = BigInteger.ONE.shiftLeft(32)
        val n = pubKey.modulus
        val r = BigInteger.ONE.shiftLeft(keySizeWords * 32)
        val rr = r.multiply(r).mod(n)
        val n0inv = r32.subtract(n.mod(r32).modInverse(r32)).toInt()

        val buf = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(keySizeWords)
        buf.putInt(n0inv)

        var remN = n
        for (i in 0 until keySizeWords) {
            buf.putInt(remN.mod(r32).toInt())
            remN = remN.shiftRight(32)
        }
        var remRR = rr
        for (i in 0 until keySizeWords) {
            buf.putInt(remRR.mod(r32).toInt())
            remRR = remRR.shiftRight(32)
        }
        buf.putInt(pubKey.publicExponent.toInt())

        val b64 = Base64.encodeToString(buf.array(), Base64.NO_WRAP)
        return "$b64 maxdoze@android\u0000".toByteArray(Charsets.US_ASCII)
    }
}
