package com.rix.vpn.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.rix.vpn.core.IpFamily
import com.rix.vpn.core.LogLevel
import com.rix.vpn.core.PerfProfile
import com.rix.vpn.core.PsiphonProtocol
import com.rix.vpn.core.RixMode
import com.rix.vpn.core.ScanMode
import com.rix.vpn.core.SplitMode
import com.rix.vpn.core.Transport

/**
 * Two languages, one screen each.
 *
 * Every literal is written at its call site as `s("فارسی", "English")` rather
 * than pulled out of a resource table by key. It costs a second argument, and
 * it buys the property that matters here: a translated string cannot go
 * missing, because the compiler will not compile a call without it, and a
 * screen reads the same in both languages side by side. The Persian wording
 * stays the first argument because it is the original.
 *
 * The names that come from the core -- [Transport], [ScanMode] and the rest --
 * are translated by the extensions below instead of in the enums themselves,
 * so the wire model does not have to know what the UI looks like.
 */
@Immutable
class Strings(val en: Boolean) {

    /** Picks the wording for the current language. */
    fun s(fa: String, en: String): String = if (this.en) en else fa
}

val LocalStrings = staticCompositionLocalOf { Strings(en = false) }

// ------------------------------------------------------------------- enums

fun Transport.label(s: Strings): String = if (!s.en) label else when (this) {
    Transport.MASQUE_H3 -> "MASQUE / HTTP-3"
    Transport.MASQUE_H2 -> "MASQUE / HTTP-2"
    Transport.WIREGUARD -> "WireGuard"
    Transport.GOOL -> "Gool (WG inside MASQUE)"
    Transport.GOOL_CLASSIC -> "Gool classic (WG in WG)"
    Transport.MIM -> "MASQUE in MASQUE"
}

fun Transport.desc(s: Strings): String = if (!s.en) desc else when (this) {
    Transport.MASQUE_H3 ->
        "HTTP/3 over QUIC: the lowest latency and the best speed on a phone."
    Transport.MASQUE_H2 ->
        "HTTP/2 over TLS on TCP 443: the most stable choice in Iran, and the first " +
            "fallback when the others cannot connect."
    Transport.WIREGUARD ->
        "Plain WireGuard: the lightest and the least power-hungry, but usually " +
            "blocked in Iran."
    Transport.GOOL ->
        "WireGuard wrapped in MASQUE: a balance between stability and disguise."
    Transport.GOOL_CLASSIC ->
        "A nested tunnel with two WireGuard layers, for very strict networks."
    Transport.MIM ->
        "Two MASQUE layers: the most resistance to DPI, at a little extra latency."
}

fun Transport.badge(s: Strings): String? = if (!s.en) badge else when (this) {
    Transport.MASQUE_H3 -> "Recommended"
    Transport.MASQUE_H2 -> "Compatible"
    Transport.WIREGUARD -> "Low power"
    Transport.GOOL -> "Balanced"
    Transport.MIM -> "Max disguise"
    Transport.GOOL_CLASSIC -> null
}

fun ScanMode.label(s: Strings): String = if (!s.en) label else when (this) {
    ScanMode.DEFAULT -> "Core default"
    ScanMode.TURBO -> "Turbo (fastest)"
    ScanMode.BALANCED -> "Balanced"
    ScanMode.THOROUGH -> "Thorough"
    ScanMode.VERIFIED -> "Verified"
    ScanMode.IRONCLAD -> "Ironclad (real test)"
}

fun ScanMode.desc(s: Strings): String = when (this) {
    ScanMode.DEFAULT -> s.s(
        "هسته خودش بین Turbo و Balanced انتخاب می‌کند؛ برای بیشتر شبکه‌ها همین کافی است.",
        "The core chooses between Turbo and Balanced; the right default for most networks."
    )
    ScanMode.TURBO -> s.s(
        "سریع‌ترین جست‌وجو؛ چند کاندید اول را می‌آزماید و زود وصل می‌شود، اما روی شبکهٔ شلوغ ممکن است گیت‌وی بهتری را از دست بدهد.",
        "The fastest search: tests the first few candidates and connects quickly, but may miss a better gateway on a busy network."
    )
    ScanMode.BALANCED -> s.s(
        "تعادل سرعت و دقت؛ تعداد بیشتری آدرس را می‌آزماید و معمولاً پایدارترین انتخاب روی موبایل است.",
        "A balance of speed and accuracy: probes more addresses and is usually the most stable choice on mobile."
    )
    ScanMode.THOROUGH -> s.s(
        "جست‌وجوی کامل؛ کندتر وصل می‌شود ولی گیت‌وی‌های بیشتری را می‌بیند. مناسب شبکه‌های سخت‌گیر.",
        "A thorough search: slower to connect but sees more gateways. For strict networks."
    )
    ScanMode.VERIFIED -> s.s(
        "هر کاندید فقط بعد از عبور ترافیک واقعی پذیرفته می‌شود؛ کندتر، اما اتصال اثبات‌شده.",
        "A candidate is accepted only after real traffic crosses it: slower, but proven."
    )
    ScanMode.IRONCLAD -> s.s(
        "سخت‌گیرترین حالت؛ یک درخواست HTTP واقعی قبل از انتخاب انجام می‌شود. بیشترین زمان، کمترین احتمال خطا.",
        "The strictest mode: a real HTTP request is made before choosing. Most time, least chance of a false positive."
    )
}

fun IpFamily.label(s: Strings): String = if (!s.en) label else when (this) {
    IpFamily.V4 -> "IPv4"
    IpFamily.V6 -> "IPv6"
    IpFamily.BOTH -> "Both"
}

fun PerfProfile.label(s: Strings): String = if (!s.en) label else when (this) {
    PerfProfile.LOW -> "Low power"
    PerfProfile.MEDIUM -> "Balanced"
    PerfProfile.HIGH -> "High"
}

fun LogLevel.label(s: Strings): String = if (!s.en) label else when (this) {
    LogLevel.ERROR -> "Error"
    LogLevel.WARN -> "Warn"
    LogLevel.INFO -> "Info"
    LogLevel.DEBUG -> "Debug"
    LogLevel.TRACE -> "Trace"
}

fun SplitMode.label(s: Strings): String = if (!s.en) label else when (this) {
    SplitMode.ALL -> "All apps"
    SplitMode.ONLY -> "Selected only"
    SplitMode.EXCEPT -> "All except selected"
}

fun PsiphonProtocol.label(s: Strings): String = if (!s.en) label else when (this) {
    PsiphonProtocol.AUTO -> "Automatic (Psiphon's choice)"
    PsiphonProtocol.PERFORMANCE -> "Speed"
    PsiphonProtocol.COMPATIBLE -> "Compatibility"
}

fun PsiphonProtocol.desc(s: Strings): String = when (this) {
    PsiphonProtocol.AUTO -> s.s(
        "خود سایفون تصمیم میگیرد؛ برای بیشتر شبکهها همین بهترین است.",
        "Psiphon decides; the right answer on most networks."
    )
    PsiphonProtocol.PERFORMANCE -> s.s(
        "پروتکلهای مستقیم و سریع سایفون.",
        "Psiphon's direct, faster protocols."
    )
    PsiphonProtocol.COMPATIBLE -> s.s(
        "همهٔ شکلها، از جمله SSH ساده و آنهایی که از پشت CDN میگذرند.",
        "Every shape, including plain SSH and the CDN-fronted ones."
    )
}

fun RixMode.label(s: Strings): String = if (!s.en) label else when (this) {
    RixMode.TUNNEL -> "Full tunnel"
    RixMode.PROXY -> "Proxy (SOCKS5)"
}

fun RixMode.short(s: Strings): String = if (!s.en) short else when (this) {
    RixMode.TUNNEL -> "All apps"
    RixMode.PROXY -> "Selected apps"
}

fun RixMode.desc(s: Strings): String = if (!s.en) desc else when (this) {
    RixMode.TUNNEL ->
        "VpnService captures the whole phone's traffic and hands it to the core; " +
            "no app can route around it."
    RixMode.PROXY ->
        "Nothing is captured: only a local SOCKS5 endpoint on 127.0.0.1 is opened " +
            "for you to point apps at."
}