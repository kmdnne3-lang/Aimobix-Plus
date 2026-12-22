package com.aimobix.plus.vpn

import android.os.ParcelFileDescriptor
import java.io.FileOutputStream
import java.io.FileInputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.Random
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Minimal, real DNS relay for the DNS-mode VPN tunnel.
 *
 * It reads IP packets from the TUN device, extracts UDP/53 queries destined to the
 * configured DNS servers, forwards them through a protected datagram socket (outside
 * the tunnel) and writes the replies back into the tunnel.
 *
 * Only UDP DNS packets are routed into the tunnel (the VpnService adds /32 routes for
 * the DNS servers only), so other traffic is untouched.
 */
class DnsRelay(
    private val tun: ParcelFileDescriptor,
    private val dnsServers: List<InetAddress>,
    private val protector: (DatagramSocket) -> Unit
) {

    private val running = AtomicBoolean(false)
    private var readThread: Thread? = null
    private var output: FileOutputStream? = null
    private val pool: ExecutorService = Executors.newCachedThreadPool()
    private val random = Random()
    private val outputLock = Any()

    val rxBytes = AtomicLong(0)
    val txBytes = AtomicLong(0)

    fun start() {
        if (!running.compareAndSet(false, true)) return
        output = FileOutputStream(tun.fileDescriptor)
        readThread = Thread({ loop() }, "aimobix-dns-relay").apply { start() }
    }

    fun stop() {
        running.set(false)
        pool.shutdownNow()
        runCatching { output?.close() }
        runCatching { FileInputStream(tun.fileDescriptor).channel.close() }
        readThread = null
    }

    private fun loop() {
        val input = FileInputStream(tun.fileDescriptor)
        val buf = ByteArray(65536)
        while (running.get()) {
            val n = try {
                input.read(buf)
            } catch (_: Exception) {
                break
            }
            if (n > 0) handlePacket(buf, n)
        }
    }

    private fun handlePacket(buf: ByteArray, n: Int) {
        if (n < 20) return
        val version = (buf[0].toInt() shr 4) and 0x0F
        if (version != 4) return // DNS mode routes IPv4 DNS servers only
        val ihl = (buf[0].toInt() and 0x0F) * 4
        if (n < ihl || ihl < 20) return
        val totalLen = u16(buf, 2)
        if (totalLen < ihl || totalLen > n) return
        val proto = buf[9].toInt() and 0xFF
        if (proto != 17) return // UDP only
        // Skip fragmented datagrams
        val fragOffset = u16(buf, 6) and 0x1FFF
        if (fragOffset != 0) return

        val srcIp = InetAddress.getByAddress(buf.copyOfRange(12, 16))
        val dstIp = InetAddress.getByAddress(buf.copyOfRange(16, 20))
        if (dnsServers.none { it == dstIp }) return

        val udpOff = ihl
        if (totalLen < udpOff + 8) return
        val srcPort = u16(buf, udpOff)
        val dstPort = u16(buf, udpOff + 2)
        if (dstPort != 53) return
        val udpLen = u16(buf, udpOff + 4)
        val payloadLen = udpLen - 8
        if (payloadLen <= 0 || udpOff + 8 + payloadLen > totalLen) return

        val payload = buf.copyOfRange(udpOff + 8, udpOff + 8 + payloadLen)
        rxBytes.addAndGet(totalLen.toLong())
        val query = payload
        pool.execute {
            relayQuery(srcIp, srcPort, dstIp, query)
        }
    }

    private fun relayQuery(srcIp: InetAddress, srcPort: Int, dnsIp: InetAddress, query: ByteArray) {
        if (!running.get()) return
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            protector(socket)
            socket.soTimeout = SOCKET_TIMEOUT_MS
            socket.send(DatagramPacket(query, query.size, InetSocketAddress(dnsIp, 53)))
            val respBuf = ByteArray(MAX_RESPONSE_SIZE)
            val packet = DatagramPacket(respBuf, respBuf.size)
            socket.receive(packet)
            val response = packet.data.copyOf(packet.length)
            socket.close()
            socket = null
            if (response.size > MTU) return // oversized UDP response would exceed the TUN MTU
            val outPacket = buildResponsePacket(srcIp, srcPort, dnsIp, response)
            txBytes.addAndGet(outPacket.size.toLong())
            val out = output ?: return
            synchronized(outputLock) {
                out.write(outPacket)
                out.flush()
            }
        } catch (_: Exception) {
            // Query dropped; the resolver will retry on its own.
        } finally {
            runCatching { socket?.close() }
        }
    }

    /** Builds a complete IPv4 + UDP packet carrying the DNS response. */
    private fun buildResponsePacket(
        srcIp: InetAddress,
        srcPort: Int,
        dnsIp: InetAddress,
        payload: ByteArray
    ): ByteArray {
        val totalLen = 20 + 8 + payload.size
        val packet = ByteArray(totalLen)

        // ---- UDP header ----
        packet[20] = 53.toByte()          // src port (DNS)
        packet[21] = 0
        packet[22] = (srcPort shr 8).toByte()
        packet[23] = srcPort.toByte()
        val udpLen = 8 + payload.size
        packet[24] = (udpLen shr 8).toByte()
        packet[25] = udpLen.toByte()
        // checksum filled later
        System.arraycopy(payload, 0, packet, 28, payload.size)

        val srcAddr = srcIp.address
        val dnsAddr = dnsIp.address

        // UDP checksum with pseudo header (IPv4)
        packet[26] = 0; packet[27] = 0
        val udpChecksum = checksum(
            packet, 20, udpLen,
            pseudoHeader(srcAddr, dnsAddr, udpLen)
        )
        packet[26] = (udpChecksum shr 8).toByte()
        packet[27] = (udpChecksum and 0xFF).toByte()

        // ---- IPv4 header ----
        packet[0] = 0x45                  // version 4, IHL 5
        packet[1] = 0                     // TOS
        packet[2] = (totalLen shr 8).toByte()
        packet[3] = totalLen.toByte()
        val id = random.nextInt(0xFFFF)
        packet[4] = (id shr 8).toByte()
        packet[5] = (id and 0xFF).toByte()
        packet[6] = 0x40                  // Don't Fragment
        packet[7] = 0
        packet[8] = 64                    // TTL
        packet[9] = 17                    // UDP
        packet[10] = 0; packet[11] = 0    // checksum filled later
        System.arraycopy(dnsAddr, 0, packet, 12, 4)   // source = DNS server
        System.arraycopy(srcAddr, 0, packet, 16, 4)   // destination = original requester

        val ipChecksum = checksum(packet, 0, 20, null)
        packet[10] = (ipChecksum shr 8).toByte()
        packet[11] = (ipChecksum and 0xFF).toByte()
        return packet
    }

    private fun pseudoHeader(src: ByteArray, dst: ByteArray, udpLen: Int): ByteArray {
        val pseudo = ByteArray(12)
        System.arraycopy(src, 0, pseudo, 0, 4)
        System.arraycopy(dst, 0, pseudo, 4, 4)
        pseudo[8] = 0
        pseudo[9] = 17
        pseudo[10] = (udpLen shr 8).toByte()
        pseudo[11] = (udpLen and 0xFF).toByte()
        return pseudo
    }

    /** Standard Internet checksum over [offset, offset+length) plus optional pseudo header. */
    private fun checksum(data: ByteArray, offset: Int, length: Int, pseudo: ByteArray?): Int {
        var sum: Long = 0
        if (pseudo != null) {
            var i = 0
            while (i < pseudo.size) {
                sum += ((pseudo[i].toInt() and 0xFF) shl 8) or (pseudo[i + 1].toInt() and 0xFF)
                i += 2
            }
        }
        var i = offset
        val end = offset + length
        while (i < end - 1) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (end - i == 1) {
            sum += (data[i].toInt() and 0xFF) shl 8
        }
        while (sum shr 16 != 0L) {
            sum = (sum and 0xFFFF) + (sum shr 16)
        }
        return (sum.toInt().inv()) and 0xFFFF
    }

    private fun u16(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private companion object {
        const val SOCKET_TIMEOUT_MS = 5000
        const val MTU = 1500
        const val MAX_RESPONSE_SIZE = 65535
    }
}
