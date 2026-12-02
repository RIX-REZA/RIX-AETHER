package com.rix.vpn.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager
import android.util.Log

/**
 * Per-carrier defaults that are safe to apply without asking.
 *
 * The Iranian mobile networks behave differently enough that one MTU and one
 * scan mode cannot be right for all of them: MCI's LTE path drops 1500-byte
 * packets and is aggressive about UDP, while Irancell carries MASQUE/H3 well.
 * These adjustments only ever make a value *more conservative*; a user who
 * chose a smaller MTU or a stricter scan mode keeps it.
 *
 * Nothing here is a claim about a carrier's internals. It is a conservative
 * response to the two failures this app sees most on mobile: oversized packets
 * disappearing after the handshake, and a UDP-first transport being blocked
 * while TCP 443 works.
 */
object CarrierProfile {

    data class Tuned(
        val carrier: String,
        val options: RixOptions,
        val notes: List<String>
    )

    /** MCC/MNC for the three Iranian mobile operators. */
    private const val MCI = "43211"
    private const val IRANCELL = "43235"
    private const val RIGHTEL = "43220"

    fun apply(context: Context, requested: RixOptions): Tuned {
        if (!requested.smartCarrier) return Tuned("", requested, emptyList())

        val cellular = isCellular(context)
        if (!cellular) return Tuned("", requested, emptyList())

        val operator = operatorKey(context)
        val mci = operator == MCI
        val irancell = operator == IRANCELL
        val rightel = operator == RIGHTEL

        val notes = mutableListOf<String>()
        var tuned = requested

        // A 1500-byte TUN MTU is correct on Ethernet and wrong on every mobile
        // network: the outer QUIC/TLS packet plus headers no longer fits the
        // carrier's path MTU, so the first large response vanishes and the
        // session looks "connected but dead". 1280 is the IPv6 minimum and is
        // safe on all three networks; 1400 is a good compromise elsewhere.
        val mtu = when {
            mci || rightel -> minOf(requested.mtu, 1280)
            else -> minOf(requested.mtu, 1400)
        }
        if (mtu != requested.mtu) {
            tuned = tuned.copy(mtu = mtu)
            notes += "carrier $operator: MTU ${requested.mtu} → $mtu"
        }

        // TCP 443 is the one port that survives every Iranian mobile package;
        // MASQUE/H2 is therefore the safe first fallback, and on MCI it is a
        // better first choice than QUIC. The chain still starts with whatever
        // the user picked, so this only changes what comes next.
        if (requested.scanMode == ScanMode.DEFAULT || requested.scanMode == ScanMode.TURBO) {
            val mode = if (mci || rightel) ScanMode.BALANCED else ScanMode.THOROUGH
            tuned = tuned.copy(scanMode = mode)
            notes += "carrier $operator: scan ${requested.scanMode.name} → ${mode.name}"
        }

        // DPI on these networks reassembles TLS records; splitting the first
        // flight is the cheapest workaround and costs no measurable latency.
        if ((mci || rightel) && !requested.fragment) {
            tuned = tuned.copy(fragment = true)
            notes += "carrier $operator: packet fragmentation on"
        }

        // A keepalive shorter than the carrier's NAT idle timeout keeps the
        // mapping alive when the phone is idle with the screen off.
        if (mci && requested.keepalive < 5) {
            tuned = tuned.copy(keepalive = 5)
            notes += "carrier $operator: keepalive → 5s"
        }

        val label = when {
            mci -> "MCI"
            irancell -> "Irancell"
            rightel -> "Rightel"
            operator.isNotEmpty() -> operator
            else -> "cellular"
        }
        if (notes.isNotEmpty()) {
            notes.forEach { Log.i("CarrierProfile", it) }
        }
        return Tuned(label, tuned, notes)
    }

    private fun isCellular(context: Context): Boolean = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    } catch (t: Throwable) {
        Log.w("CarrierProfile", "network detection failed: ${t.message}")
        false
    }

    private fun operatorKey(context: Context): String = try {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        tm.networkOperator.orEmpty().trim()
    } catch (t: Throwable) {
        ""
    }
}
