using System.Collections.Concurrent;
using System.Diagnostics;
using System.Numerics;
using System.Net;
using System.Net.Security;
using System.Net.Sockets;
using System.Security.Cryptography.X509Certificates;
using System.Text;
using System.Text.Json;

namespace Rix.Windows;

/// <summary>
/// The Cloudflare edge scanner.
///
/// The tunnel must not be chained to one hard-coded address. This layer fetches
/// Cloudflare's published ranges, keeps them in a cache that survives restarts,
/// probes candidate addresses directly (never through the tunnel), ranks them,
/// and hands the best one to the core as <c>--peer</c>.
///
/// The probe is deliberately modest: a TCP connect, a TLS handshake and a tiny
/// HTTPS request to Cloudflare's own speed endpoint. That is enough to tell a
/// reachable edge from a black hole, and it produces the four numbers the
/// screen shows -- latency, success rate, jitter and a small throughput sample.
/// It is not a bandwidth benchmark, and the UI does not present it as one.
/// </summary>
public sealed record IpEndpoint(string Address, int Port);

/// <summary>
/// A bundled source of 200 real Cloudflare edge addresses, spread across all
/// of Cloudflare's published IPv4 ranges, plus the six best-known anycast
/// addresses. It is carried in the app so a scan never depends on reaching
/// cloudflare.com's list endpoint: the scan probes these addresses directly,
/// and when no address answers, one of them is picked at random for the
/// connection instead of pinning a single hard-coded IP.
/// </summary>
public static class CloudflareFallbackIps
{
    public static readonly string[] Pool =
    {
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
    };

    /// <summary>A different address on each call, so launches do not pin one
    /// IP when the scan could not pick a verified winner.</summary>
    public static string Random()
    {
        var i = System.Random.Shared.Next(Pool.Length);
        return Pool[i];
    }
}

public sealed class IpScanOptions
{
    /// <summary>Endpoints probed at the same time. Higher is faster and noisier.</summary>
    public int Concurrency { get; set; } = 128;

    /// <summary>Per-attempt limit for connect + TLS + the first bytes.</summary>
    public int TimeoutMs { get; set; } = 1200;

    /// <summary>How many times each address is tried, for success rate and jitter.</summary>
    public int Samples { get; set; } = 1;

    /// <summary>The ports Cloudflare serves the edge on. Three instead of
    /// six: on a filtered network every closed port costs a full timeout per
    /// address, and 443/2053/8443 already cover the ones that answer there.</summary>
    public int[] Ports { get; set; } = { 443, 2053, 8443 };

    public bool IncludeIpv6 { get; set; }

    /// <summary>Addresses sampled from each published range. A /13 has 500k
    /// addresses; probing all of them is a port scan, not a scan for an edge.</summary>
    public int AddressesPerRange { get; set; } = 3;

    /// <summary>Take a small throughput sample. Off makes a scan much lighter.</summary>
    public bool MeasureSpeed { get; set; } = true;

    /// <summary>Stable seed so builds and tests enumerate the same addresses.</summary>
    public int Seed { get; set; } = 0x524958;

    /// <summary>Include the bundled 200-IP Cloudflare source in the candidate
    /// set. The app always wants this; tests that assert exact counts over a
    /// scripted range turn it off.</summary>
    public bool UseBundledSource { get; set; } = true;

    /// <summary>Extra addresses to include, for example a known-good seed.</summary>
    public IReadOnlyList<string> Seeds { get; set; } = new[]
    {
        "162.159.192.1", "162.159.198.2", "162.159.197.1",
        "188.114.96.1", "162.159.36.1", "162.159.46.1",
    };
}

public sealed record ProbeResult(bool Ok, double LatencyMs, double BytesPerSecond, long Bytes)
{
    public static readonly ProbeResult Failed = new(false, 0, 0, 0);
}

public interface IIpProbe
{
    Task<ProbeResult> ProbeAsync(string address, int port, IpScanOptions options, CancellationToken token);
}

public sealed record ScanCandidate
{
    public string Address { get; init; } = "";
    public int Port { get; init; }
    public double LatencyMs { get; init; }
    public double JitterMs { get; init; }
    public double SuccessRate { get; init; }
    public double SpeedBps { get; init; }
    public int Successes { get; init; }
    public int Attempts { get; init; }
    public double Score { get; init; }
    public DateTime At { get; init; } = DateTime.UtcNow;

    public string Endpoint => Address.Contains(':') ? $"[{Address}]:{Port}" : $"{Address}:{Port}";

    public override string ToString() =>
        $"{Endpoint}  {LatencyMs:0}ms  {SuccessRate:P0}  jitter {JitterMs:0}ms  score {Score:0.000}";
}

public sealed record ScanProgress
{
    public int Done { get; init; }
    public int Total { get; init; }
    public int Working { get; init; }
    public string Current { get; init; } = "";
    public ScanCandidate Best { get; init; }
    public bool Running { get; init; }

    public double Fraction => Total <= 0 ? 0 : Math.Clamp((double)Done / Total, 0, 1);
}

/// <summary>
/// The ranking rule, extracted as a pure function so it can be tested without
/// a network. Latency and jitter are normalised against ceilings rather than
/// the current sample set, so a scan of only bad addresses still scores them
/// badly instead of promoting one of them to 1.0.
/// </summary>
public static class IpScoring
{
    public const double LatencyCeilingMs = 800;
    public const double JitterCeilingMs = 400;
    public const double SpeedCeilingBps = 4 * 1024 * 1024;

    public static double Score(double successRate, double latencyMs, double jitterMs, double speedBps)
    {
        var success = Math.Clamp(successRate, 0, 1);
        var latency = 1 - Math.Clamp(latencyMs / LatencyCeilingMs, 0, 1);
        var jitter = 1 - Math.Clamp(jitterMs / JitterCeilingMs, 0, 1);
        var speed = Math.Clamp(speedBps / SpeedCeilingBps, 0, 1);

        // Success dominates: a fast address that answers half the time is worse
        // than a slower one that always answers.
        return Math.Round(0.55 * success + 0.30 * latency + 0.10 * jitter + 0.05 * speed, 6);
    }
}

/// <summary>Cloudflare's published ranges, cached on disk.</summary>
public sealed class CloudflareRanges
{
    public DateTime FetchedAt { get; set; } = DateTime.MinValue;
    public List<string> V4 { get; set; } = new();
    public List<string> V6 { get; set; } = new();

    /// <summary>Used when the network and the cache are both unavailable. These
    /// are Cloudflare's long-standing ranges, not a guess at new ones.</summary>
    public static CloudflareRanges BuiltIn() => new()
    {
        FetchedAt = DateTime.MinValue,
        // The ranges the core's own prober uses for MASQUE/WARP. The old
        // list was every Cloudflare customer range: those addresses answer
        // TLS, look excellent in a latency ranking, and then are rejected by
        // the tunnel because they are not WARP gateways.
        V4 = new List<string>
        {
            "162.159.192.0/24", "162.159.193.0/24", "162.159.195.0/24",
            "162.159.196.0/24", "162.159.197.0/24", "162.159.198.0/24",
            "162.159.199.0/24", "162.159.204.0/24", "188.114.96.0/24",
            "188.114.98.0/24", "162.159.36.0/24", "162.159.46.0/24",
        },
        V6 = new List<string>
        {
            "2400:cb00::/32", "2606:4700::/32", "2803:f800::/32",
            "2405:b500::/32", "2405:8100::/32", "2a06:98c0::/29",
            "2c0f:f248::/32",
        },
    };

    public static string CachePath => Path.Combine(AppState.Dir, "cloudflare-ranges.json");

    public static readonly TimeSpan Ttl = TimeSpan.FromDays(7);

    /// <summary>
    /// Loads the ranges: fresh cache, else the published lists, else a stale
    /// cache, else the built-in copy. Always returns something usable.
    /// </summary>
    public static async Task<(CloudflareRanges Ranges, string Source)> LoadAsync(
        HttpClient http, CancellationToken token)
    {
        var cached = ReadCache();
        if (cached != null && DateTime.UtcNow - cached.FetchedAt < Ttl)
            return (cached, "cache");

        if (http != null)
        {
            try
            {
                var v4 = await FetchListAsync(http, "https://www.cloudflare.com/ips-v4", token);
                var v6 = await FetchListAsync(http, "https://www.cloudflare.com/ips-v6", token);
                if (v4.Count > 0)
                {
                    var fresh = new CloudflareRanges
                    {
                        FetchedAt = DateTime.UtcNow,
                        V4 = v4,
                        V6 = v6,
                    };
                    WriteCache(fresh);
                    return (fresh, "network");
                }
            }
            catch
            {
                // Fall through to the cache; this is exactly what the cache is
                // for, and a scan with week-old ranges is still useful.
            }
        }

        if (cached != null) return (cached, "stale-cache");
        return (BuiltIn(), "built-in");
    }

    private static async Task<List<string>> FetchListAsync(HttpClient http, string url, CancellationToken token)
    {
        var text = await http.GetStringAsync(url, token);
        return text.Split('\n', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries)
            .Where(line => line.Contains('/') && !line.StartsWith('#'))
            .ToList();
    }

    public static CloudflareRanges ReadCache()
    {
        try
        {
            if (!File.Exists(CachePath)) return null;
            return JsonSerializer.Deserialize<CloudflareRanges>(File.ReadAllText(CachePath));
        }
        catch
        {
            return null;
        }
    }

    public static void WriteCache(CloudflareRanges ranges)
    {
        try
        {
            Directory.CreateDirectory(AppState.Dir);
            File.WriteAllText(CachePath, JsonSerializer.Serialize(ranges,
                new JsonSerializerOptions { WriteIndented = true }));
        }
        catch
        {
            // A read-only data folder must not break scanning.
        }
    }

    /// <summary>
    /// Addresses to probe. Deterministic for a given seed, so a rescan tests
    /// the addresses the last one did rather than a fresh lottery.
    /// </summary>
    public IEnumerable<string> CandidateAddresses(IpScanOptions options)
    {
        var seen = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var lists = new List<List<string>> { V4 };
        if (options.IncludeIpv6) lists.Add(V6);

        foreach (var list in lists)
        {
            foreach (var range in list)
            {
                if (!TryParseCidr(range, out var network, out var prefix)) continue;
                var bits = network.AddressFamily == AddressFamily.InterNetwork ? 32 : 128;
                var count = BigInteger.One << (bits - prefix);
                var take = Math.Max(1, options.AddressesPerRange);
                var stride = BigInteger.Max(BigInteger.One, count / take);
                var seed = BigInteger.Abs(new BigInteger(options.Seed));

                for (var i = 0; i < take; i++)
                {
                    // A stable offset per index keeps the sample spread across
                    // the range instead of always testing the network address.
                    var offset = (new BigInteger(i) * stride + seed) % count;
                    var address = Add(network, offset);
                    if (address != null && seen.Add(address)) yield return address;
                }
            }
        }

        foreach (var seed in options.Seeds ?? Array.Empty<string>())
        {
            if (IPAddress.TryParse(seed, out _) && seen.Add(seed)) yield return seed;
        }
    }

    private static bool TryParseCidr(string cidr, out IPAddress network, out int prefix)
    {
        network = null;
        prefix = 0;
        if (string.IsNullOrWhiteSpace(cidr)) return false;
        var parts = cidr.Split('/');
        if (parts.Length != 2) return false;
        if (!IPAddress.TryParse(parts[0], out network)) return false;
        if (!int.TryParse(parts[1], out prefix)) return false;
        var max = network.AddressFamily == AddressFamily.InterNetwork ? 32 : 128;
        return prefix >= 0 && prefix <= max;
    }

    private static string Add(IPAddress network, BigInteger offset)
    {
        var bytes = network.GetAddressBytes();
        var add = offset.ToByteArray(isUnsigned: true, isBigEndian: true);
        var carry = 0;
        for (int i = bytes.Length - 1, j = add.Length - 1; i >= 0; i--, j--)
        {
            var sum = bytes[i] + (j >= 0 ? add[j] : 0) + carry;
            bytes[i] = (byte)(sum & 0xff);
            carry = sum >> 8;
        }
        return new IPAddress(bytes).ToString();
    }
}

/// <summary>
/// The real probe. Any certificate is accepted: the question here is "does this
/// address complete a TLS handshake and serve bytes", not "is this host who it
/// says it is". Identity is checked by the tunnel's own TLS to Cloudflare.
/// </summary>
public sealed class TlsIpProbe : IIpProbe
{
    private static readonly HttpClient Speed = new(new SocketsHttpHandler
    {
        ConnectTimeout = TimeSpan.FromSeconds(4),
        PooledConnectionLifetime = TimeSpan.FromMinutes(2),
    })
    {
        Timeout = Timeout.InfiniteTimeSpan,
    };

    public async Task<ProbeResult> ProbeAsync(string address, int port, IpScanOptions options, CancellationToken token)
    {
        using var timeout = CancellationTokenSource.CreateLinkedTokenSource(token);
        timeout.CancelAfter(Math.Max(250, options.TimeoutMs));
        var clock = Stopwatch.StartNew();

        try
        {
            using var client = new TcpClient(address.Contains(':') ? AddressFamily.InterNetworkV6 : AddressFamily.InterNetwork);
            await client.ConnectAsync(address, port, timeout.Token);

            await using var ssl = new SslStream(client.GetStream(), false,
                (_, _, _, _) => true);
            await ssl.AuthenticateAsClientAsync(new SslClientAuthenticationOptions
            {
                // speed.cloudflare.com is served by the same edge and has a
                // small download endpoint, so one handshake gives both the TLS
                // proof and something to time.
                TargetHost = "speed.cloudflare.com",
                EnabledSslProtocols = System.Security.Authentication.SslProtocols.Tls12 |
                                      System.Security.Authentication.SslProtocols.Tls13,
            }, timeout.Token);

            var latency = clock.Elapsed.TotalMilliseconds;

            if (!options.MeasureSpeed)
                return new ProbeResult(true, latency, 0, 0);

            var request =
                "GET /__down?bytes=4096 HTTP/1.1\r\n" +
                "Host: speed.cloudflare.com\r\n" +
                "User-Agent: RIX-Scanner/1.0\r\n" +
                "Accept: */*\r\n" +
                "Connection: close\r\n\r\n";
            var requestBytes = Encoding.ASCII.GetBytes(request);
            await ssl.WriteAsync(requestBytes, timeout.Token);
            await ssl.FlushAsync(timeout.Token);

            var buffer = new byte[4096];
            var readClock = Stopwatch.StartNew();
            var total = 0;
            while (total < buffer.Length)
            {
                var read = await ssl.ReadAsync(buffer.AsMemory(total), timeout.Token);
                if (read <= 0) break;
                total += read;
                // Stop at the end of the body rather than waiting for the close.
                if (total >= 512 && readClock.ElapsedMilliseconds > 1) break;
            }

            var elapsed = Math.Max(0.001, readClock.Elapsed.TotalSeconds);
            // The first chunk includes headers; treat it as a throughput hint,
            // never as a measurement of the user's line rate.
            var bytes = Math.Max(0, total);
            var bps = bytes / elapsed;
            return new ProbeResult(true, latency, bps, bytes);
        }
        catch (Exception)
        {
            return ProbeResult.Failed;
        }
    }
}

/// <summary>
/// Runs a scan over the candidate set and produces a ranked result.
/// </summary>
public sealed class IpScanner
{
    private readonly IIpProbe _probe;
    private readonly HttpClient _http;

    public IpScanner(IIpProbe probe = null, HttpClient http = null)
    {
        _probe = probe ?? new TlsIpProbe();
        _http = http;
    }

    public async Task<List<ScanCandidate>> ScanAsync(
        IpScanOptions options,
        CloudflareRanges ranges,
        IProgress<ScanProgress> progress,
        CancellationToken token,
        Action<ScanCandidate> onFirstCandidate = null)
    {
        // The bundled 200-address source is the primary candidate set: it is
        // real Cloudflare address space carried in the app, so the scan is a
        // genuine direct TCP+TLS probe of real addresses even when the list
        // endpoint is unreachable. Published ranges add extra samples when
        // available, but are never required for the scan to run.
        var addresses = (options.UseBundledSource ? CloudflareFallbackIps.Pool : Array.Empty<string>())
            .Concat(ranges.CandidateAddresses(options))
            .Distinct(StringComparer.OrdinalIgnoreCase)
            .ToList();
        var results = new ConcurrentBag<ScanCandidate>();
        var done = 0;
        var working = 0;
        var announced = 0;
        ScanCandidate best = null;

        var parallel = new ParallelOptions
        {
            MaxDegreeOfParallelism = Math.Clamp(options.Concurrency, 1, 128),
            CancellationToken = token,
        };

        await Parallel.ForEachAsync(addresses, parallel, async (address, ct) =>
        {
            Interlocked.Increment(ref working);
            try
            {
                var candidate = await ProbeAddressAsync(address, options, ct);
                if (candidate != null)
                {
                    results.Add(candidate);
                    lock (results)
                    {
                        if (best == null || candidate.Score > best.Score) best = candidate;
                    }
                    // Hand the very first verified address straight out: the
                    // host can open the session on it without waiting for the
                    // remaining hundreds of probes to finish.
                    if (onFirstCandidate != null && Interlocked.Exchange(ref announced, 1) == 0)
                    {
                        try { onFirstCandidate(candidate); } catch { }
                    }
                }
            }
            finally
            {
                Interlocked.Decrement(ref working);
                var current = Interlocked.Increment(ref done);
                progress?.Report(new ScanProgress
                {
                    Done = current,
                    Total = addresses.Count,
                    Working = Math.Max(0, working),
                    Current = address,
                    Best = best,
                    Running = true,
                });
            }
        });

        return results
            .OrderByDescending(c => c.Score)
            .ThenBy(c => c.LatencyMs)
            .ToList();
    }

    /// <summary>
    /// Tries the ports in order until one completes, then samples it. The port
    /// that answered is part of the result: a blocked 443 is not a blocked IP.
    /// </summary>
    private async Task<ScanCandidate> ProbeAddressAsync(string address, IpScanOptions options, CancellationToken token)
    {
        var samples = new List<(double Latency, double Bps)>();
        var attempts = 0;
        var successes = 0;
        var port = 0;

        foreach (var candidatePort in options.Ports.Distinct())
        {
            var ok = 0;
            var local = new List<(double Latency, double Bps)>();

            for (var i = 0; i < Math.Max(1, options.Samples); i++)
            {
                attempts++;
                var result = await _probe.ProbeAsync(address, candidatePort, options, token);
                if (!result.Ok) continue;
                ok++;
                successes++;
                local.Add((result.LatencyMs, result.BytesPerSecond));
            }

            if (ok > 0)
            {
                port = candidatePort;
                samples = local;
                break;
            }
        }

        if (port == 0 || samples.Count == 0) return null;

        var latency = Median(samples.Select(s => s.Latency).ToList());
        var jitter = Jitter(samples.Select(s => s.Latency).ToList());
        var speed = Median(samples.Select(s => s.Bps).ToList());
        var successRate = (double)successes / Math.Max(1, attempts);

        return new ScanCandidate
        {
            Address = address,
            Port = port,
            LatencyMs = latency,
            JitterMs = jitter,
            SuccessRate = successRate,
            SpeedBps = speed,
            Successes = successes,
            Attempts = attempts,
            Score = IpScoring.Score(successRate, latency, jitter, speed),
            At = DateTime.UtcNow,
        };
    }

    private static double Median(List<double> values)
    {
        if (values.Count == 0) return 0;
        values.Sort();
        var middle = values.Count / 2;
        return values.Count % 2 == 1
            ? values[middle]
            : (values[middle - 1] + values[middle]) / 2;
    }

    private static double Jitter(List<double> values)
    {
        if (values.Count < 2) return 0;
        var mean = values.Average();
        return values.Select(v => Math.Abs(v - mean)).Average();
    }
}

/// <summary>What the scanner remembers between runs.</summary>
public sealed class IpScanCache
{
    public DateTime ScannedAt { get; set; }
    public string Source { get; set; } = "";
    public List<ScanCandidate> Ranked { get; set; } = new();

    /// <summary>The peer the previous session used, persisted so the next
    /// launch continues the rotation rather than reopening on the same
    /// top-ranked address every time.</summary>
    public string LastPeer { get; set; } = "";

    [System.Text.Json.Serialization.JsonIgnore]
    public ScanCandidate Best => Ranked.FirstOrDefault();

    public static string PathOnDisk => Path.Combine(AppState.Dir, "ip-scan.json");

    public static IpScanCache Load()
    {
        try
        {
            if (!File.Exists(PathOnDisk)) return new IpScanCache();
            var cache = JsonSerializer.Deserialize<IpScanCache>(File.ReadAllText(PathOnDisk)) ?? new IpScanCache();
            // A cached winner from the old general-purpose Cloudflare pool is
            // not a WARP endpoint. Keeping it would silently override every
            // fresh scan for a day, so it is discarded with the cache.
            var known = new HashSet<string>(CloudflareFallbackIps.Pool, StringComparer.OrdinalIgnoreCase);
            cache.Ranked = cache.Ranked.Where(c => known.Contains(c.Address)).ToList();
            if (cache.LastPeer.Split(':').FirstOrDefault() is { } last && !known.Contains(last))
                cache.LastPeer = "";
            return cache;
        }
        catch
        {
        }
        return new IpScanCache();
    }

    public void Save()
    {
        try
        {
            Directory.CreateDirectory(AppState.Dir);
            File.WriteAllText(PathOnDisk, JsonSerializer.Serialize(this,
                new JsonSerializerOptions { WriteIndented = true }));
        }
        catch
        {
        }
    }
}

/// <summary>
/// The long-lived scanner.
///
/// One scan is one scan: a second caller joins the scan already in flight
/// instead of starting another, and the automatic scan happens at most once
/// per launch. There is deliberately no periodic loop -- a scanner that keeps
/// re-probing the same addresses makes the app look busy, spends network and
/// battery, and never connects a moment sooner. Rescanning is the user's
/// choice, or the single scan a connect asks for when nothing was ever
/// scanned.
/// </summary>
public sealed class IpScannerService : IDisposable
{
    private readonly IpScanner _scanner;
    private readonly HttpClient _http;
    private readonly object _gate = new();
    private Task<IpScanCache> _inflight;
    private CancellationTokenSource _auto;
    private bool _autoRan;
    private int _scanId;
    private bool _disposed;

    public IpScannerService(IpScanner scanner = null, HttpClient http = null)
    {
        _http = http ?? new HttpClient { Timeout = TimeSpan.FromSeconds(20) };
        _scanner = scanner ?? new IpScanner(null, _http);
    }

    public event Action<ScanProgress> Progress;
    public event Action<IpScanCache> Completed;
    public event Action<ScanCandidate> BestChanged;
    /// <summary>Raised the moment the first address of a scan answers. The
    /// host uses it to start the connection on that address immediately,
    /// while the rest of the scan keeps going in the background.</summary>
    public event Action<ScanCandidate> FirstCandidate;
    public event Action<string> Log;

    public IpScanCache Cache { get; private set; } = IpScanCache.Load();

    public ScanCandidate Best => Cache.Best;

    public bool IsScanning
    {
        get { lock (_gate) return _inflight != null; }
    }

    public IpScanOptions Options { get; set; } = new();

    /// <summary>
    /// One scan now. A concurrent call joins the scan already running and
    /// resolves with its result -- it never starts a second probe storm.
    /// </summary>
    public Task<IpScanCache> ScanNowAsync(CancellationToken token)
    {
        lock (_gate)
        {
            if (_disposed) return Task.FromResult(Cache);
            if (_inflight != null) return _inflight;
            var id = ++_scanId;
            var task = ScanCoreAsync(token, id);
            _inflight = task;
            return task;
        }
    }

    private async Task<IpScanCache> ScanCoreAsync(CancellationToken token, int id)
    {
        try
        {
            Log?.Invoke("scan: شروع / starting");

            var (ranges, source) = await CloudflareRanges.LoadAsync(_http, token);
            Log?.Invoke($"scan: {ranges.V4.Count + ranges.V6.Count} ranges from {source}");

            // Progress must be delivered on the reporting thread. Progress<T>
            // posts to the thread pool, so a queued "running" report could
            // arrive after the final "not running" one and leave the screen
            // spinning on a scan that had already finished.
            var reportGate = new object();
            var lastReport = 0;
            var progress = new InlineProgress<ScanProgress>(p =>
            {
                // The UI is a WebView; one message every few candidates is
                // enough to move a bar and does not flood the bridge. The
                // decision is serialised because probes report in parallel.
                bool send;
                lock (reportGate)
                {
                    send = p.Done - lastReport >= 3 || p.Done >= p.Total;
                    if (send) lastReport = p.Done;
                }
                if (send) Progress?.Invoke(p);
            });

            var announced = 0;
            void OnFirst(ScanCandidate candidate)
            {
                if (candidate == null) return;
                if (Interlocked.Exchange(ref announced, 1) == 1) return;
                Log?.Invoke($"scan: اولین آدرس پاسخ داد / first address answered — {candidate.Endpoint}");
                try { FirstCandidate?.Invoke(candidate); } catch { }
            }

            var ranked = await _scanner.ScanAsync(Options, ranges, progress, token, OnFirst);

            var fresh = new IpScanCache
            {
                ScannedAt = DateTime.UtcNow,
                Source = source,
                Ranked = ranked,
            };

            var previousBest = Cache.Best;
            Cache = fresh;
            fresh.Save();

            Progress?.Invoke(new ScanProgress
            {
                Done = ranked.Count,
                Total = ranked.Count,
                Best = fresh.Best,
                Running = false,
            });
            Completed?.Invoke(fresh);

            if (fresh.Best != null && (previousBest == null ||
                previousBest.Endpoint != fresh.Best.Endpoint))
            {
                BestChanged?.Invoke(fresh.Best);
            }

            Log?.Invoke($"scan: {ranked.Count} usable, best {fresh.Best?.Endpoint ?? "none"}");
            return fresh;
        }
        catch (OperationCanceledException)
        {
            Log?.Invoke("scan: لغو شد / cancelled");
            return Cache;
        }
        catch (Exception ex)
        {
            Log?.Invoke("scan: خطا / failed — " + ex.Message);
            return Cache;
        }
        finally
        {
            var mine = false;
            lock (_gate)
            {
                if (id == _scanId)
                {
                    _inflight = null;
                    mine = true;
                }
            }
            if (mine)
                Progress?.Invoke(new ScanProgress
                {
                    Running = false,
                    Done = Cache.Ranked.Count,
                    Total = Cache.Ranked.Count,
                    Best = Cache.Best,
                });
        }
    }

    /// <summary>
    /// The single automatic scan of this launch, a few seconds after start so
    /// the first connect owns the link. Calling it again is a no-op: this is
    /// a latch, not a timer.
    /// </summary>
    public void Start()
    {
        lock (_gate)
        {
            if (_disposed || _autoRan || _auto != null) return;
            _autoRan = true;
            _auto = new CancellationTokenSource();
        }
        _ = AutoScanOnceAsync(_auto.Token);
    }

    private async Task AutoScanOnceAsync(CancellationToken token)
    {
        try
        {
            // Eight seconds: the first connect gets the link and the CPU to
            // itself. The scan is for failover and for the screen, never a
            // gate on the connection.
            await Task.Delay(TimeSpan.FromSeconds(8), token);
            await ScanNowAsync(token);
        }
        catch (OperationCanceledException)
        {
        }
        finally
        {
            CancellationTokenSource own;
            lock (_gate)
            {
                own = _auto;
                _auto = null;
            }
            try { own?.Dispose(); } catch { }
        }
    }

    /// <summary>Cancels the automatic scan (Psiphon, or scanning turned off).
    /// A scan the user started is left alone.</summary>
    public void Stop()
    {
        CancellationTokenSource auto;
        lock (_gate)
        {
            auto = _auto;
            _auto = null;
        }
        try { auto?.Cancel(); auto?.Dispose(); } catch { }
    }

    public void Dispose()
    {
        if (_disposed) return;
        _disposed = true;
        Stop();
        _http.Dispose();
    }
}

/// <summary>
/// An <see cref="IProgress{T}"/> that calls its handler on the reporting
/// thread instead of posting to the thread pool. <see cref="Progress{T}"/>
/// reorders reports against synchronous ones, which is how a finished scan
/// could keep drawing as if it were still running.
/// </summary>
internal sealed class InlineProgress<T> : IProgress<T>
{
    private readonly Action<T> _handler;

    public InlineProgress(Action<T> handler) => _handler = handler;

    public void Report(T value) => _handler(value);
}
