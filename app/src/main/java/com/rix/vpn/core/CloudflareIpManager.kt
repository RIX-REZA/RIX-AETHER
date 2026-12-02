package com.rix.vpn.core

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Manages Cloudflare IPv4/IPv6 ranges and implements smart IP selection with operator-aware caching.
 *
 * Fetches the official Cloudflare IP ranges from https://www.cloudflare.com/ips-v4 and ips-v6,
 * caches them, and evaluates individual IPs within those ranges based on real
 * protocol-level connectivity tests (not just ping). The best IP is selected
 * dynamically and can change when network conditions degrade.
 *
 * Features:
 * - Operator/SIM-aware persistent caching (stores best IPs per carrier)
 * - Parallel probing for faster evaluation
 * - Geographic diversity in IP sampling
 * - Automatic re-evaluation on network changes
 * - Fallback to known good IPs when scanning fails
 *
 * The evaluation opens a direct TCP connection and completes a real TLS
 * handshake with the edge (SNI included), so an address that passes is one
 * that genuinely answered -- never a symbolic check.
 */
object CloudflareIpManager {

    private const val CF_IPV4_URL = "https://www.cloudflare.com/ips-v4"
    private const val CF_IPV6_URL = "https://www.cloudflare.com/ips-v6"
    private const val CACHE_DURATION_MS = 24 * 60 * 60 * 1000L // 24 hours
    private const val PROBE_TIMEOUT_MS = 1800L
    private const val MAX_IPS_TO_TEST = 200
    private const val MIN_SUCCESSFUL_PROBES = 3
    private const val PARALLEL_PROBES = 80

    /** The host name the edge is asked for during the TLS probe. It is served
     * by the same anycast edge as the tunnel, and it gives the handshake the
     * SNI Cloudflare requires. */
    private const val SNI_HOST = "speed.cloudflare.com"

    /**
     * How long a scan that found nothing is trusted. Without this, every call
     * to [getBestIp] re-probed all 200 addresses -- which is what made the app
     * look like it scanned over and over on a network where nothing answers.
     */
    private const val EMPTY_RESULT_COOLDOWN_MS = 10 * 60 * 1000L
    private const val PREFS_NAME = "rix_ip_scanner_cache"
    private const val SCORE_FRESHNESS_MS = 5 * 60 * 1000L // 5 minutes
    private const val OPERATOR_CACHE_DURATION_MS = 7 * 24 * 60 * 60 * 1000L // 7 days

    /**
     * Bumped whenever the address pool changes. A cached winner from an older
     * pool is not a valid measurement any more: 1.0.8 could cache 1.1.1.1,
     * which answers TLS but is not a WARP MASQUE endpoint, and it stayed the
     * "best" address for a week. On the first run after an upgrade the per
     * operator entries are dropped so the scan has to prove a real WARP edge.
     */
    private const val CACHE_SCHEMA = 2

    // Known reliable Cloudflare IPs as fallback (covers major ranges)
    private val FALLBACK_IPS = listOf(
        "162.159.192.1",
        "162.159.198.2",
        "162.159.197.1",
        "188.114.96.1",
        "162.159.36.1",
        "162.159.46.1",
        "162.159.192.18",
        "162.159.193.18",
        "162.159.195.18",
        "162.159.196.18",
        "162.159.197.18",
        "162.159.198.18",
        "162.159.199.18",
        "162.159.204.18",
        "188.114.96.18",
        "188.114.97.18",
        "188.114.98.18",
        "188.114.99.18",
        "162.159.36.18",
        "162.159.46.18",
        "162.159.192.35",
        "162.159.193.35",
        "162.159.195.35",
        "162.159.196.35",
    )

    /**
     * A bundled source of 200 real WARP/MASQUE edge addresses, taken from the
     * ranges the core itself probes, plus the best-known gateways.
     * The scan probes these addresses directly with TCP and TLS: it needs no
     * reachable cloudflare.com list endpoint, and it is not a symbolic check.
     * When no address answers, one of these is picked at random for the
     * connection, so nothing is ever pinned to a single IP.
     */
    private val SOURCE_IPS = listOf(
        "162.159.192.1",
        "162.159.198.2",
        "162.159.197.1",
        "188.114.96.1",
        "162.159.36.1",
        "162.159.46.1",
        "162.159.192.18",
        "162.159.193.18",
        "162.159.195.18",
        "162.159.196.18",
        "162.159.197.18",
        "162.159.198.18",
        "162.159.199.18",
        "162.159.204.18",
        "188.114.96.18",
        "188.114.97.18",
        "188.114.98.18",
        "188.114.99.18",
        "162.159.36.18",
        "162.159.46.18",
        "162.159.192.35",
        "162.159.193.35",
        "162.159.195.35",
        "162.159.196.35",
        "162.159.197.35",
        "162.159.198.35",
        "162.159.199.35",
        "162.159.204.35",
        "188.114.96.35",
        "188.114.97.35",
        "188.114.98.35",
        "188.114.99.35",
        "162.159.36.35",
        "162.159.46.35",
        "162.159.192.52",
        "162.159.193.52",
        "162.159.195.52",
        "162.159.196.52",
        "162.159.197.52",
        "162.159.198.52",
        "162.159.199.52",
        "162.159.204.52",
        "188.114.96.52",
        "188.114.97.52",
        "188.114.98.52",
        "188.114.99.52",
        "162.159.36.52",
        "162.159.46.52",
        "162.159.192.69",
        "162.159.193.69",
        "162.159.195.69",
        "162.159.196.69",
        "162.159.197.69",
        "162.159.198.69",
        "162.159.199.69",
        "162.159.204.69",
        "188.114.96.69",
        "188.114.97.69",
        "188.114.98.69",
        "188.114.99.69",
        "162.159.36.69",
        "162.159.46.69",
        "162.159.192.86",
        "162.159.193.86",
        "162.159.195.86",
        "162.159.196.86",
        "162.159.197.86",
        "162.159.198.86",
        "162.159.199.86",
        "162.159.204.86",
        "188.114.96.86",
        "188.114.97.86",
        "188.114.98.86",
        "188.114.99.86",
        "162.159.36.86",
        "162.159.46.86",
        "162.159.192.103",
        "162.159.193.103",
        "162.159.195.103",
        "162.159.196.103",
        "162.159.197.103",
        "162.159.198.103",
        "162.159.199.103",
        "162.159.204.103",
        "188.114.96.103",
        "188.114.97.103",
        "188.114.98.103",
        "188.114.99.103",
        "162.159.36.103",
        "162.159.46.103",
        "162.159.192.120",
        "162.159.193.120",
        "162.159.195.120",
        "162.159.196.120",
        "162.159.197.120",
        "162.159.198.120",
        "162.159.199.120",
        "162.159.204.120",
        "188.114.96.120",
        "188.114.97.120",
        "188.114.98.120",
        "188.114.99.120",
        "162.159.36.120",
        "162.159.46.120",
        "162.159.192.137",
        "162.159.193.137",
        "162.159.195.137",
        "162.159.196.137",
        "162.159.197.137",
        "162.159.198.137",
        "162.159.199.137",
        "162.159.204.137",
        "188.114.96.137",
        "188.114.97.137",
        "188.114.98.137",
        "188.114.99.137",
        "162.159.36.137",
        "162.159.46.137",
        "162.159.192.154",
        "162.159.193.154",
        "162.159.195.154",
        "162.159.196.154",
        "162.159.197.154",
        "162.159.198.154",
        "162.159.199.154",
        "162.159.204.154",
        "188.114.96.154",
        "188.114.97.154",
        "188.114.98.154",
        "188.114.99.154",
        "162.159.36.154",
        "162.159.46.154",
        "162.159.192.171",
        "162.159.193.171",
        "162.159.195.171",
        "162.159.196.171",
        "162.159.197.171",
        "162.159.198.171",
        "162.159.199.171",
        "162.159.204.171",
        "188.114.96.171",
        "188.114.97.171",
        "188.114.98.171",
        "188.114.99.171",
        "162.159.36.171",
        "162.159.46.171",
        "162.159.192.188",
        "162.159.193.188",
        "162.159.195.188",
        "162.159.196.188",
        "162.159.197.188",
        "162.159.198.188",
        "162.159.199.188",
        "162.159.204.188",
        "188.114.96.188",
        "188.114.97.188",
        "188.114.98.188",
        "188.114.99.188",
        "162.159.36.188",
        "162.159.46.188",
        "162.159.192.205",
        "162.159.193.205",
        "162.159.195.205",
        "162.159.196.205",
        "162.159.197.205",
        "162.159.198.205",
        "162.159.199.205",
        "162.159.204.205",
        "188.114.96.205",
        "188.114.97.205",
        "188.114.98.205",
        "188.114.99.205",
        "162.159.36.205",
        "162.159.46.205",
        "162.159.192.222",
        "162.159.193.222",
        "162.159.195.222",
        "162.159.196.222",
        "162.159.197.222",
        "162.159.198.222",
        "162.159.199.222",
        "162.159.204.222",
        "188.114.96.222",
        "188.114.97.222",
        "188.114.98.222",
        "188.114.99.222",
        "162.159.36.222",
        "162.159.46.222",
        "162.159.192.239",
        "162.159.193.239",
        "162.159.195.239",
        "162.159.196.239",
        "162.159.197.239",
        "162.159.198.239",
        "162.159.199.239",
        "162.159.204.239",
        "188.114.96.239",
        "188.114.97.239",
        "188.114.98.239",
        "188.114.99.239",
    )

    /** A different real address on every call. */
    fun randomSourceIp(): String = SOURCE_IPS.random()

    private val _cachedRanges = AtomicReference<IpRangeCache>()
    private val _ipScores = ConcurrentHashMap<String, IpScore>()
    private val _currentBestIp = AtomicReference<String?>()
    private val _lastEvaluationTime = AtomicLong(0)
    private val _operatorKey = AtomicReference<String?>() // Current operator identifier (MCC-MNC)
    private val _prefs = AtomicReference<SharedPreferences?>()

    /** Official Cloudflare IP ranges, cached with timestamp. */
    private data class IpRangeCache(
        val ranges: List<String>,
        val fetchedAt: Long
    )

    /** Result of evaluating a single IP with protocol-level probe. Public for CoreCoordinator access. */
    data class IpScore(
        val ip: String,
        val latencyMs: Long,
        val successRate: Double,
        val probeTime: Long,
        val operatorKey: String = "",
        val isReachable: Boolean = false
    ) {
        /** Composite score: lower latency + higher success rate = better. */
        val compositeScore: Double
            get() = if (isReachable && successRate > 0) {
                (1.0 / (latencyMs + 1)) * successRate * 1000
            } else {
                0.0
            }

        fun copyWith(
            ip: String = this.ip,
            latencyMs: Long = this.latencyMs,
            successRate: Double = this.successRate,
            probeTime: Long = this.probeTime,
            operatorKey: String = this.operatorKey,
            isReachable: Boolean = this.isReachable
        ): IpScore = IpScore(ip, latencyMs, successRate, probeTime, operatorKey, isReachable)
    }

    /** Initializes the manager with application context. Call once at app startup. */
    fun initialize(context: Context) {
        if (_prefs.get() != null) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _prefs.set(prefs)
        if (prefs.getInt("schema", 0) < CACHE_SCHEMA) {
            val editor = prefs.edit()
            prefs.all.keys
                .filter { it.startsWith("best_ip_") || it.startsWith("best_ip_time_") }
                .forEach { editor.remove(it) }
            editor.putInt("schema", CACHE_SCHEMA).apply()
            _currentBestIp.set(null)
            _ipScores.clear()
        }
    }

    /** What the home screen's scan card shows. */
    data class ScanUi(
        val scanning: Boolean = false,
        val best: IpScore? = null,
        val done: Int = 0,
        val total: Int = 0,
        val current: String = "",
        val ranked: List<IpScore> = emptyList(),
        val lastScanAt: Long = 0L
    )

    private val _ui = MutableStateFlow(
        ScanUi(lastScanAt = _lastEvaluationTime.get())
    )
    val ui: StateFlow<ScanUi> = _ui.asStateFlow()

    /** One scan at a time, whoever asks. */
    private val scanLock = kotlinx.coroutines.sync.Mutex()

    /** True once this process has run its automatic scan. */
    @Volatile private var warmedUp = false

    /** When a full probe pass last finished, successful or not. */
    @Volatile private var lastAttemptAt = 0L

    /**
     * The already-scanned best IP, without any network work. The connect path
     * uses this and only this: a connection is never slowed down by, nor made
     * to wait for, a scan. Scanning happens at app entry in the background,
     * or when the user asks for it.
     */
    fun peekCachedBest(): IpScore? {
        val ip = _currentBestIp.get() ?: return null
        // An address that is no longer in the bundled pool cannot be trusted
        // even if a score for it is still in memory: the pool is the set the
        // core is known to accept.
        if (ip !in SOURCE_IPS) return null
        return _ipScores[ip]?.takeIf {
            System.currentTimeMillis() - it.probeTime < SCORE_FRESHNESS_MS
        }
    }

    /**
     * One background scan. Runs once at app entry (so the cached best is
     * ready before the user ever presses connect) and whenever the user asks
     * again. It never runs as part of a connection attempt.
     */
    suspend fun warmUp(context: Context, forceRefresh: Boolean = false) {
        initialize(context)

        // Exactly one automatic scan per process. An activity that is
        // recreated (rotation, theme change) must not start another, and a
        // second caller joins the running one instead of probing again.
        if (!forceRefresh && warmedUp) return
        if (!scanLock.tryLock()) return
        try {
            if (!forceRefresh && warmedUp) return
            _ui.value = _ui.value.copy(scanning = true)

            // getBestIp returns the fresh cache instantly; it only evaluates
            // when the cache is stale, which is exactly the one scan wanted.
            // The first address that answers is published while the scan is
            // still running, so a connect right after it uses that address.
            getBestIp(context, forceRefresh = forceRefresh, onFirst = { first ->
                _ui.value = _ui.value.copy(scanning = true, best = first)
            })
            warmedUp = true
        } catch (t: Throwable) {
            Log.w("CloudflareIp", "warm-up scan failed: ${t.message}")
        } finally {
            scanLock.unlock()
            _ui.value = _ui.value.copy(
                scanning = false,
                best = peekCachedBest() ?: _ui.value.best,
                current = "",
                lastScanAt = _lastEvaluationTime.get()
            )
        }
    }

    /**
     * Gets the best IP for the current network/operator.
     * Returns a cached IP if fresh, otherwise evaluates and caches new best IP.
     * ALWAYS returns a fallback IP (never null) to ensure connectivity.
     */
    suspend fun getBestIp(
        context: Context,
        port: Int = 443,
        forceRefresh: Boolean = false,
        onFirst: ((IpScore) -> Unit)? = null
    ): String {
        val operatorKey = detectOperatorKey(context) ?: "unknown"
        _operatorKey.set(operatorKey)

        // Check cached best IP for this operator
        val cachedBest = _currentBestIp.get()
        if (!forceRefresh && cachedBest != null && isScoreFresh(cachedBest)) {
            return cachedBest
        }

        // Try to get cached best IP for this specific operator
        val operatorCached = getCachedBestIpForOperator(operatorKey)
        if (!forceRefresh && operatorCached != null && isScoreFresh(operatorCached)) {
            _currentBestIp.set(operatorCached)
            return operatorCached
        }

        // A scan that just found nothing is not repeated on every caller:
        // nothing has changed on the network in ten minutes. The connection
        // simply takes the core's own path, exactly like the original client.
        val now = System.currentTimeMillis()
        if (!forceRefresh && lastAttemptAt > 0 && now - lastAttemptAt < EMPTY_RESULT_COOLDOWN_MS) {
            return _currentBestIp.get() ?: randomSourceIp()
        }

        // Evaluate the bundled 200-IP source. If no address answers, pick a
        // random real address from it rather than pinning one hardcoded IP.
        val evaluated = evaluateAndSelectBestIp(context, port, operatorKey, forceRefresh, onFirst)
        return evaluated ?: randomSourceIp()
    }

    /** Detects the current SIM operator (MCC-MNC) for operator-aware caching. */
    private fun detectOperatorKey(context: Context): String? {
        try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            val networkOperator = tm.networkOperator // MCC+MNC (e.g., "43211" for Irancell)
            return if (networkOperator.isNotBlank()) networkOperator else null
        } catch (e: Exception) {
            Log.w("CloudflareIp", "Failed to detect operator", e)
            return null
        }
    }

    /** Checks if cached IP score is still fresh. */
    private fun isScoreFresh(ip: String): Boolean {
        if (ip !in SOURCE_IPS) return false
        val score = _ipScores[ip]
        return score != null && (System.currentTimeMillis() - score.probeTime) < SCORE_FRESHNESS_MS
    }

    /** Fetches Cloudflare IP ranges from the official source. */
    private suspend fun fetchRangesIfNeeded(context: Context, forceRefresh: Boolean): List<String> {
        val cached = _cachedRanges.get()
        val now = System.currentTimeMillis()
        if (!forceRefresh && cached != null && (now - cached.fetchedAt) < CACHE_DURATION_MS) {
            return cached.ranges
        }

        return withContext(Dispatchers.IO) {
            val prefs = _prefs.get()
            val cachedV4 = prefs?.getString("cached_ranges_v4", "")
            val cachedV6 = prefs?.getString("cached_ranges_v6", "")
            val cachedTime = prefs?.getLong("cached_time", 0) ?: 0

            if (!forceRefresh && cachedTime > 0 && (now - cachedTime) < CACHE_DURATION_MS && cachedV4?.isNotEmpty() == true) {
                val ranges = (cachedV4 + "\n" + cachedV6).split("\n").filter { it.isNotBlank() }
                _cachedRanges.set(IpRangeCache(ranges, cachedTime))
                ranges
            } else {
                val v4Ranges = fetchUrl(CF_IPV4_URL)
                // IPv6 samples are not used by the IPv4 probe path below, so
                // fetching the v6 list would only add a second timeout.
                val v6Ranges = emptyList<String>()
                val allRanges = (v4Ranges + v6Ranges).filter { it.isNotBlank() }

                if (allRanges.isNotEmpty()) {
                    _cachedRanges.set(IpRangeCache(allRanges, now))
                    prefs?.edit()
                        ?.putString("cached_ranges_v4", v4Ranges.joinToString("\n"))
                        ?.putString("cached_ranges_v6", v6Ranges.joinToString("\n"))
                        ?.putLong("cached_time", now)
                        ?.apply()
                }

                if (allRanges.isEmpty() && cached != null) {
                    cached.ranges
                } else {
                    allRanges
                }
            }
        }
    }

    private suspend fun fetchUrl(urlString: String): List<String> = withContext(Dispatchers.IO) {
        try {
            val url = URL(urlString)
            val connection = url.openConnection() as HttpURLConnection
            // The bundled 200 addresses are the primary source; this list is
            // an optional extra. A blocked endpoint must not stall the scan
            // for half a minute before the first real probe.
            connection.connectTimeout = 3000
            connection.readTimeout = 3000
            connection.requestMethod = "GET"
            connection.addRequestProperty("User-Agent", "RIX-AETHER/1.8")
            if (connection.responseCode == 200) {
                BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                    reader.readText().split("\n").map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("#") }
                }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Log.w("CloudflareIp", "Failed to fetch $urlString", e)
            emptyList()
        }
    }

    /**
     * Probes the bundled Cloudflare edge addresses with real TCP and TLS
     * handshakes and selects the best. Everything is measured directly; nothing
     * here is symbolic and nothing waits for a list endpoint that a filtered
     * network may never answer.
     */
    private suspend fun evaluateAndSelectBestIp(
        context: Context,
        port: Int,
        operatorKey: String,
        forceRefresh: Boolean,
        onFirst: ((IpScore) -> Unit)? = null
    ): String? = coroutineScope {
        // The published list is optional, so it is fetched while the bundled
        // probes are already running. A blocked endpoint costs this scan a
        // few seconds at most instead of the whole scan.
        val rangesDeferred = async(Dispatchers.IO) {
            try {
                fetchRangesIfNeeded(context, forceRefresh)
            } catch (t: Throwable) {
                // A cancelled scan must stay cancelled; only a network
                // failure is treated as "no extra ranges".
                if (t is kotlinx.coroutines.CancellationException) throw t
                Log.w("CloudflareIp", "range lookup failed: ${t.message}")
                emptyList()
            }
        }

        val scores = java.util.Collections.synchronizedList(mutableListOf<IpScore>())
        // A phone on a metered cell is not a desktop: eighty simultaneous TLS
        // handshakes make the radio, not the network, the bottleneck and can
        // starve the very DNS/TCP the tunnel needs. Fewer workers still finish
        // the scan quickly, and the latency scores are measured without the
        // handset queueing its own probes.
        val workers = runCatching {
            if (isNetworkMetered(context)) minOf(PARALLEL_PROBES, 48) else PARALLEL_PROBES
        }.getOrDefault(PARALLEL_PROBES)
        val semaphore = Semaphore(workers)
        var published = false
        var first: IpScore? = null
        val done = AtomicInteger(0)
        val total = AtomicInteger(SOURCE_IPS.size)

        lastAttemptAt = System.currentTimeMillis()
        Log.i("CloudflareIp", "Probing ${SOURCE_IPS.size} real bundled edge addresses")
        _ui.value = _ui.value.copy(
            scanning = true,
            done = 0,
            total = SOURCE_IPS.size,
            current = "",
            ranked = emptyList()
        )

        // One address: TCP connect, TLS handshake, score. The first reachable
        // address is published immediately so the screen has something real
        // to show while the remaining probes finish.
        suspend fun probe(ip: String): IpScore? {
            semaphore.acquire()
            var scored: IpScore? = null
            try {
                val result = evaluateIp(ip, port)
                if (result != null) {
                    scored = result.copyWith(operatorKey = operatorKey)
                    scores.add(scored!!)
                    _ipScores[scored!!.ip] = scored!!

                    if (scored!!.isReachable) {
                        val announce = synchronized(scores) {
                            if (published) false else {
                                published = true
                                true
                            }
                        }
                        if (announce) {
                            _currentBestIp.set(scored!!.ip)
                            _lastEvaluationTime.set(System.currentTimeMillis())
                            cacheBestIpForOperator(scored!!.ip, operatorKey)
                            first = scored
                            try {
                                onFirst?.invoke(scored!!)
                            } catch (t: Throwable) {
                                Log.w("CloudflareIp", "first-candidate callback failed", t)
                            }
                        }
                    }
                }
            } finally {
                semaphore.release()
                val count = done.incrementAndGet()
                // A StateFlow write per address made the card flicker; a
                // handful per second is enough to show real movement.
                if (count % 4 == 0 || count >= total.get() || scored?.isReachable == true) {
                    _ui.value = _ui.value.copy(
                        scanning = true,
                        done = count,
                        total = total.get(),
                        current = ip,
                        best = _currentBestIp.get()?.let { _ipScores[it] } ?: _ui.value.best
                    )
                }
            }
            return scored
        }

        // Start the bundled probes first: they are the source that works even
        // when every published-list endpoint is blocked.
        val sourceJobs = SOURCE_IPS.map { ip -> async { probe(ip) } }

        // Give the optional list a short window while those probes run.
        val ranges = withTimeoutOrNull(3_500) { rangesDeferred.await() }.orEmpty()
        val fromRanges = if (ranges.isEmpty()) {
            emptyList()
        } else {
            sampleIpsFromRanges(ranges, 20)
        }
        total.set(SOURCE_IPS.size + fromRanges.size)
        val rangeJobs = fromRanges.map { ip -> async { probe(ip) } }

        (sourceJobs + rangeJobs).awaitAll()

        val ranked = scores
            .filter { it.isReachable }
            .sortedByDescending { it.compositeScore }
        val best = ranked.firstOrNull()

        _ui.value = _ui.value.copy(
            done = done.get(),
            total = total.get(),
            current = "",
            ranked = ranked.take(12)
        )

        if (best != null) {
            _currentBestIp.set(best.ip)
            _lastEvaluationTime.set(System.currentTimeMillis())
            cacheBestIpForOperator(best.ip, operatorKey)
            best.ip
        } else {
            first?.ip
        }
    }

    /** Tries known fallback IPs when range evaluation fails. */
    private suspend fun tryFallbackIps(port: Int): String? {
        Log.i("CloudflareIp", "Testing ${FALLBACK_IPS.size} fallback IPs")
        for (batch in FALLBACK_IPS.chunked(PARALLEL_PROBES)) {
            val deferreds = coroutineScope {
                batch.mapNotNull { ip ->
                    async<IpScore?> { evaluateIp(ip, port) }
                }.awaitAll()
            }
            val best = deferreds
                .filterNotNull()
                .filter { it.isReachable }
                .maxByOrNull { it.compositeScore }
            if (best != null) {
                cacheBestIpForOperator(best.ip, _operatorKey.get() ?: "unknown")
                return best.ip
            }
        }
        return null
    }

    /** Samples IPs from CIDR ranges deterministically. Takes first few IPs from each range for geographic diversity. */
    private fun sampleIpsFromRanges(ranges: List<String>, maxTotal: Int): List<String> {
        val ips = mutableListOf<String>()
        for (range in ranges) {
            if (ips.size >= maxTotal) break
            val ip = parseFirstIpFromCidr(range)
            if (ip != null && !ips.contains(ip)) {
                ips.add(ip)
            }
        }
        return ips
    }

    /** Parses the first IP from a CIDR notation (e.g., "104.16.0.0/12" -> "104.16.0.1"). */
    private fun parseFirstIpFromCidr(cidr: String): String? {
        return try {
            val parts = cidr.split("/")
            if (parts.size != 2) return null
            val baseIp = parts[0]
            val prefix = parts[1].toIntOrNull() ?: return null
            if (prefix < 0 || prefix > 32) return null
            val octets = baseIp.split(".").map { it.toInt() }
            if (octets.size != 4) return null
            // Return the first usable IP (base + 1)
            val firstOctets = octets.toMutableList()
            firstOctets[3] = min(firstOctets[3] + 1, 255)
            firstOctets.joinToString(".")
        } catch (e: Exception) {
            Log.w("CloudflareIp", "Failed to parse CIDR: $cidr", e)
            null
        }
    }

    /**
     * Evaluates a single IP with a real direct TCP + TLS probe.
     * Returns IpScore with latency and success metrics.
     */
    private suspend fun evaluateIp(ip: String, port: Int): IpScore? {
        val startTime = System.currentTimeMillis()
        var successCount = 0
        // One full TCP+TLS handshake is a real probe; repeating it three
        // times per address made a 200-address scan take a minute.
        val probeCount = 1

        for (i in 0 until probeCount) {
            val probeStart = System.currentTimeMillis()
            val reached = tryProbeIp(ip, port)
            val probeLatency = System.currentTimeMillis() - probeStart

            if (reached) {
                successCount++
            } else if (probeLatency > PROBE_TIMEOUT_MS) {
                break // Timeout, don't continue probing
            }
        }

        val successRate = successCount.toDouble() / probeCount
        val avgLatency = if (successCount > 0) {
            // Approximate average from successful probes
            (System.currentTimeMillis() - startTime) / successCount
        } else {
            PROBE_TIMEOUT_MS
        }

        return IpScore(
            ip = ip,
            latencyMs = avgLatency,
            successRate = successRate,
            probeTime = System.currentTimeMillis(),
            isReachable = successRate > 0.3 // At least 30% success
        )
    }

    /** Attempts a single TCP+TLS probe to the IP. */
    private suspend fun tryProbeIp(ip: String, port: Int): Boolean {
        return withContext(Dispatchers.IO) {
            // First try quick TCP connect (fails fast if IP is unreachable)
            if (!tcpProbe(ip, port)) return@withContext false
            // Then try TLS handshake (validates the IP actually speaks HTTPS)
            tlsProbe(ip, port)
        }
    }

    /** Quick TCP connect probe - fails fast if host is unreachable. */
    private fun tcpProbe(ip: String, port: Int): Boolean {
        return try {
            val socket = java.net.Socket()
            socket.setSoTimeout(PROBE_TIMEOUT_MS.toInt())
            socket.connect(java.net.InetSocketAddress(ip, port), PROBE_TIMEOUT_MS.toInt())
            socket.close()
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Full TLS handshake probe: validates that the edge really speaks TLS.
     *
     * Cloudflare routes on SNI. A handshake with no host name is rejected
     * outright, which is why a bare createSocket(ip, port) made every address
     * look dead and the scan looked like it never found anything. The
     * certificate chain still has to be trusted; the host name is not checked,
     * because the address is what is being measured.
     */
    private fun tlsProbe(ip: String, port: Int): Boolean {
        return try {
            val raw = java.net.Socket()
            raw.soTimeout = PROBE_TIMEOUT_MS.toInt()
            raw.connect(java.net.InetSocketAddress(ip, port), PROBE_TIMEOUT_MS.toInt())

            // SSLContext gives an SSLSocketFactory (the static
            // SSLSocketFactory.getDefault() is typed as SocketFactory, which
            // has no createSocket(Socket, ...) overload).
            val sslSocket = javax.net.ssl.SSLContext.getDefault().socketFactory
                .createSocket(raw, ip, port, true) as javax.net.ssl.SSLSocket
            sslSocket.sslParameters = sslSocket.sslParameters.apply {
                serverNames = listOf(javax.net.ssl.SNIHostName(SNI_HOST))
                endpointIdentificationAlgorithm = null
            }
            sslSocket.soTimeout = PROBE_TIMEOUT_MS.toInt()
            sslSocket.startHandshake()
            sslSocket.close()
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Caches the best IP for the operator in SharedPreferences. */
    private fun cacheBestIpForOperator(ip: String, operatorKey: String) {
        _prefs.get()?.edit()
            ?.putString("best_ip_$operatorKey", ip)
            ?.putLong("best_ip_time_$operatorKey", System.currentTimeMillis())
            ?.apply()
    }

    /** Retrieves cached best IP for operator if still fresh. */
    private fun getCachedBestIpForOperator(operatorKey: String): String? {
        val prefs = _prefs.get()
        val ip = prefs?.getString("best_ip_$operatorKey", "")
        val time = prefs?.getLong("best_ip_time_$operatorKey", 0) ?: 0
        val now = System.currentTimeMillis()
        if (ip?.isNotBlank() == true && ip in SOURCE_IPS &&
            (now - time) < OPERATOR_CACHE_DURATION_MS) {
            return ip
        }
        return null
    }

    /** Forces a refresh of the IP evaluation. */
    suspend fun forceRefresh(context: Context, port: Int = 443): String? {
        return getBestIp(context, port, forceRefresh = true)
    }

    /** Invalidates the current best IP (called on shutdown/failover). */
    fun invalidateCurrentBest() {
        _currentBestIp.set(null)
    }

    /** Returns the current best IP score if available. */
    fun getCurrentBestScore(): IpScore? {
        val ip = _currentBestIp.get()
        return ip?.let { _ipScores[it] }
    }

    /** Checks if network is on a metered/unmetered connection for smart refresh decisions. */
    fun isNetworkMetered(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
               caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED).not()
    }
}