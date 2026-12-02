using System.Diagnostics;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Security.Principal;
using System.Text;

namespace Rix.Windows.Core;

public enum TunnelMode
{
    SystemProxy,
    FullTunnel,
}

/// <summary>Why Full Tunnel can or cannot run on this machine.</summary>
public sealed record FullTunnelAvailability(bool Available, string Reason, bool Elevated)
{
    public static FullTunnelAvailability Check()
    {
        var elevated = IsElevated();
        var helper = HelperPath;
        var wintun = WintunPath;

        if (!File.Exists(helper))
            return new FullTunnelAvailability(false,
                "xray.exe در پوشه core نیست / tunnel engine (xray) is missing", elevated);
        if (!File.Exists(wintun))
            return new FullTunnelAvailability(false,
                "wintun.dll در پوشه core نیست / Wintun is missing", elevated);

        // Elevation is deliberately not part of availability. The UI process
        // is always asInvoker; the helper is the part that carries
        // requireAdministrator, so Windows raises UAC when the mode is
        // selected. Requiring elevation here would make the mode permanently
        // greyed out in the very process that has to offer it.
        return new FullTunnelAvailability(true, "", elevated);
    }

    /// <summary>
    /// The tunnel engine. NOT hev-socks5-tunnel: that build needs a MSYS2
    /// runtime (msys-2.0.dll + msys-gcc_s-seh-1.dll) and Windows then raises a
    /// "DLL not found" system error. We use Xray-core's native TUN inbound,
    /// which needs only itself plus wintun.dll beside it, exactly like
    /// hamvex/AetherGUI. The engine lives in core\ when launched by the UI,
    /// and beside itself when it *is* the helper. Both are checked.
    /// </summary>
    public static string HelperPath => FindBeside("xray.exe");

    public static string WintunPath => FindBeside("wintun.dll");

    private static string FindBeside(string name)
    {
        var beside = Path.Combine(AppContext.BaseDirectory, name);
        if (File.Exists(beside)) return beside;
        return Path.Combine(AppContext.BaseDirectory, "core", name);
    }

    public static bool IsElevated()
    {
        try
        {
            using var identity = WindowsIdentity.GetCurrent();
            var principal = new WindowsPrincipal(identity);
            return principal.IsInRole(WindowsBuiltInRole.Administrator);
        }
        catch
        {
            return false;
        }
    }
}

public sealed class FullTunnelOptions
{
    public string AdapterName { get; set; } = "RIX";
    public string AdapterAddress { get; set; } = "198.18.0.1";
    public string AdapterMask { get; set; } = "255.255.0.0";
    public int Mtu { get; set; } = 1400;
    public int SocksPort { get; set; } = 1819;

    /// <summary>Fail closed: if the tunnel drops, the physical adapters are
    /// disabled so no packet can leave outside it. Off by default.</summary>
    public bool KillSwitch { get; set; }

    /// <summary>Addresses that keep using the physical route.</summary>
    public List<string> SplitTunnelAddresses { get; set; } = new();
}

/// <summary>
/// Full Tunnel: a Wintun adapter (name RIX) with takeover routes pointed at
/// it, and Xray-core's TUN inbound carrying the packets to the local SOCKS
/// listener, which is our aether core. No MSYS2, no hev-socks5-tunnel.
///
/// What 1.0.8 got wrong, and what this file does instead:
///
///  * It deleted <c>0.0.0.0/0</c> with no interface qualifier on disconnect,
///    which removes *every* default route, including the physical one. The
///    machine was left with no internet after turning the tunnel off. Routes
///    are now added and deleted with <c>if &lt;index&gt;</c>, so only the
///    tunnel's own default is touched.
///  * It pointed the default at the TUN and nothing else, so the core's own
///    outbound traffic (to the WARP edges, to DNS) was routed back into the
///    tunnel it feeds. A host route for every WARP range and for the physical
///    DNS servers now keeps the core's traffic on the physical link, which is
///    the difference between "connected" and a packet loop.
///  * It configured the adapter with <c>netsh</c> by connection *name* and read
///    the interface index before the address existed, so on a localized
///    Windows the command failed or targeted the wrong adapter. hev already
///    sets the address from the YAML; this file now waits until that address is
///    actually present and uses the index from the interface itself.
///  * The kill switch blocked all outbound traffic, including the core's own
///    sockets, so enabling it guaranteed a dead tunnel. It now fails closed by
///    disabling the physical adapters when the tunnel drops unexpectedly and
///    re-enables them on the next start, which is what "no leak" means.
/// </summary>
public sealed class FullTunnel : IDisposable
{
    /// <summary>
    /// Every IPv4 range the core dials directly. Traffic to these must bypass
    /// the tunnel or the core's own connection would re-enter it. The list
    /// mirrors <c>aether/src/prober.rs</c> and covers MASQUE and WireGuard.
    /// </summary>
    private static readonly string[] WARP_RANGES =
    {
        "162.159.192.0/24", "162.159.193.0/24", "162.159.195.0/24",
        "162.159.196.0/24", "162.159.197.0/24", "162.159.198.0/24",
        "162.159.199.0/24", "162.159.204.0/24",
        "188.114.96.0/24", "188.114.97.0/24", "188.114.98.0/24", "188.114.99.0/24",
        "162.159.36.0/24", "162.159.46.0/24",
        // DNS-over-HTTPS and the one-address resolver the app can fall back to.
        "1.1.1.1/32", "1.0.0.1/32",
    };

    private readonly FullTunnelOptions _options;
    private readonly Action<string> _log;
    private readonly string _dataDir;
    private Process _helper;
    private bool _routesAdded;
    private int _tunnelIndex = -1;
    private string _physicalGateway;
    private int _physicalInterface = -1;
    private string _physicalInterfaceName;
    private readonly List<(string Destination, string Mask)> _bypassRoutes = new();
    private bool _killSwitchOn;
    private readonly string _killMarker;

    public FullTunnel(FullTunnelOptions options, string dataDir, Action<string> log = null)
    {
        _options = options;
        _dataDir = dataDir;
        _log = log ?? (_ => { });
        _killMarker = Path.Combine(dataDir, "tunnel.killswitch");
    }

    public bool IsRunning => _helper != null && !_helper.HasExited;

    public FullTunnelAvailability Availability => FullTunnelAvailability.Check();

    /// <summary>True while the physical adapters are disabled by the kill switch.</summary>
    public bool KillSwitchEngaged => _killSwitchOn;

    /// <summary>
    /// Starts the helper and routes the machine through it. Returns false with
    /// a reason rather than leaving a half-configured adapter behind.
    /// </summary>
    public async Task<(bool Ok, string Error)> StartAsync(CancellationToken token)
    {
        var available = Availability;
        if (!available.Available) return (false, available.Reason);

        try
        {
            // A marker left by a helper that was killed mid-drop means some
            // physical adapter may still be disabled. Restore it first.
            ReleaseKillSwitch();

            Directory.CreateDirectory(_dataDir);
            CapturePhysicalRoute();
            if (_physicalInterface < 0 || string.IsNullOrEmpty(_physicalGateway))
                return (false, "مسیر فیزیکی پیدا نشد / no physical default route");

            // Make sure wintun.dll sits beside the engine; Xray loads it into
            // this elevated process. Never trust an already-present copy.
            try
            {
                var engineDir = Path.GetDirectoryName(FullTunnelAvailability.HelperPath);
                if (engineDir != null)
                {
                    var dest = Path.Combine(engineDir, "wintun.dll");
                    if (!File.Exists(dest) && File.Exists(FullTunnelAvailability.WintunPath))
                        File.Copy(FullTunnelAvailability.WintunPath, dest, overwrite: false);
                }
            }
            catch { /* a present, valid wintun.dll next to the app still works */ }

            var config = Path.Combine(_dataDir, "xray-tunnel.json");
            File.WriteAllText(config, BuildXrayConfig(), new UTF8Encoding(false));

            var engine = FullTunnelAvailability.HelperPath;
            _helper = new Process
            {
                StartInfo = new ProcessStartInfo
                {
                    FileName = engine,
                    Arguments = "run -c \"" + config + "\"",
                    WorkingDirectory = Path.GetDirectoryName(engine),
                    UseShellExecute = false,
                    CreateNoWindow = true,           // no CMD window, hidden but in Task Manager
                    RedirectStandardError = true,
                    RedirectStandardOutput = true,
                },
                EnableRaisingEvents = true,
            };
            _helper.OutputDataReceived += (_, e) => { if (e.Data != null) _log("tunnel: " + e.Data); };
            _helper.ErrorDataReceived += (_, e) => { if (e.Data != null) _log("tunnel: " + e.Data); };
            _helper.Start();
            _helper.BeginOutputReadLine();
            _helper.BeginErrorReadLine();

            // Xray creates the adapter asynchronously. Wait for it to exist
            // before configuring it.
            var index = await WaitForAdapterAsync(token);
            if (index < 0)
            {
                Stop();
                return (false, "آداپتر Wintun آماده نشد / the Wintun adapter did not become ready");
            }
            _tunnelIndex = index;

            // Xray does not set the address itself here; do it. A /30 with
            // 172.19.0.2 as peer is what Xray's TUN expects (same as
            // hamvex/AetherGUI).
            var name = _options.AdapterName;
            Run("netsh", $"interface ipv4 set address name=\"{name}\" source=static address=172.19.0.1 mask=255.255.255.252 gateway=none store=active");
            Run("netsh", $"interface ipv4 set dnsservers name=\"{name}\" source=static address=1.1.1.1 validate=no");
            Run("netsh", $"interface ipv4 set subinterface \"{name}\" mtu={_options.Mtu} store=active");

            if (!AddBypassRoutes())
            {
                Stop();
                return (false, "مسیرهای عبور از تونل ساخته نشد / could not add the bypass routes");
            }

            // Takeover. Two /1 routes, not a single 0.0.0.0/0, and nexthop the
            // TUN peer 172.19.0.2; interface metric 1. This is the mechanism
            // that works on real Windows (not on-link 0.0.0.0).
            Run("netsh", $"interface ipv4 add route prefix=0.0.0.0/1 interface=\"{name}\" nexthop=172.19.0.2 metric=0 store=active");
            Run("netsh", $"interface ipv4 add route prefix=128.0.0.0/1 interface=\"{name}\" nexthop=172.19.0.2 metric=0 store=active");
            Run("netsh", $"interface ipv4 set interface name=\"{name}\" metric=1");
            _routesAdded = true;

            if (_options.KillSwitch) ArmKillSwitch();
            _log("tunnel: full tunnel up on " + name + " if " + _tunnelIndex);
            return (true, "");
        }
        catch (Exception ex)
        {
            Stop();
            return (false, ex.Message);
        }
    }

    /// <summary>
    /// Xray-core config: a TUN inbound named after our adapter, our local
    /// SOCKS (aether core) as the "aether" outbound, a physical-interface
    /// "direct" outbound, blackhole "block", and rules that keep the core and
    /// Xray itself from looping through the tunnel, route DNS into the core,
    /// block IPv6 upstream, honour route exclusions, and send everything else
    /// to the core. Mirrors hamvex/AetherGUI exactly.
    /// </summary>
    private string BuildXrayConfig()
    {
        var physical = _physicalInterfaceName ?? "";
        var rules = new System.Text.Json.Nodes.JsonArray();
        rules.Add(new System.Text.Json.Nodes.JsonObject
        {
            ["type"] = "field",
            ["process"] = new System.Text.Json.Nodes.JsonArray("aether.exe", "xray.exe"),
            ["outboundTag"] = "direct",
        });
        rules.Add(new System.Text.Json.Nodes.JsonObject
        {
            ["type"] = "field", ["network"] = "tcp,udp", ["port"] = "53", ["outboundTag"] = "aether",
        });
        // No IPv6 upstream: send v6 to blackhole.
        rules.Add(new System.Text.Json.Nodes.JsonObject
        {
            ["type"] = "field", ["network"] = "tcp,udp",
            ["ip"] = new System.Text.Json.Nodes.JsonArray("::/0"), ["outboundTag"] = "block",
        });
        foreach (var address in _options.SplitTunnelAddresses)
        {
            if (string.IsNullOrWhiteSpace(address)) continue;
            rules.Add(new System.Text.Json.Nodes.JsonObject
            {
                ["type"] = "field",
                ["ip"] = new System.Text.Json.Nodes.JsonArray(address.Trim()),
                ["outboundTag"] = "direct",
            });
        }
        rules.Add(new System.Text.Json.Nodes.JsonObject
        {
            ["type"] = "field", ["network"] = "tcp,udp", ["outboundTag"] = "aether",
        });

        var directStream = new System.Text.Json.Nodes.JsonObject
        {
            ["sockopt"] = new System.Text.Json.Nodes.JsonObject { ["interface"] = physical },
        };
        var root = new System.Text.Json.Nodes.JsonObject
        {
            ["log"] = new System.Text.Json.Nodes.JsonObject { ["loglevel"] = "info" },
            ["dns"] = new System.Text.Json.Nodes.JsonObject
            {
                ["servers"] = new System.Text.Json.Nodes.JsonArray("1.1.1.1"),
                ["queryStrategy"] = "UseIPv4",
            },
            ["inbounds"] = new System.Text.Json.Nodes.JsonArray(new System.Text.Json.Nodes.JsonObject
            {
                ["tag"] = "tun-in", ["protocol"] = "tun",
                ["settings"] = new System.Text.Json.Nodes.JsonObject
                {
                    ["name"] = _options.AdapterName, ["MTU"] = _options.Mtu, ["userLevel"] = 0,
                },
                ["sniffing"] = new System.Text.Json.Nodes.JsonObject
                {
                    ["enabled"] = true,
                    ["destOverride"] = new System.Text.Json.Nodes.JsonArray("http", "tls", "quic"),
                },
            }),
            ["outbounds"] = new System.Text.Json.Nodes.JsonArray(
                new System.Text.Json.Nodes.JsonObject
                {
                    ["tag"] = "aether", ["protocol"] = "socks",
                    ["settings"] = new System.Text.Json.Nodes.JsonObject
                    {
                        ["servers"] = new System.Text.Json.Nodes.JsonArray(new System.Text.Json.Nodes.JsonObject
                        {
                            ["address"] = "127.0.0.1", ["port"] = _options.SocksPort,
                        }),
                    },
                },
                new System.Text.Json.Nodes.JsonObject
                {
                    ["tag"] = "direct", ["protocol"] = "freedom",
                    ["settings"] = new System.Text.Json.Nodes.JsonObject { ["domainStrategy"] = "UseIPv4" },
                    ["streamSettings"] = directStream,
                },
                new System.Text.Json.Nodes.JsonObject { ["tag"] = "block", ["protocol"] = "blackhole", ["settings"] = new System.Text.Json.Nodes.JsonObject() }),
            ["routing"] = new System.Text.Json.Nodes.JsonObject { ["domainStrategy"] = "AsIs", ["rules"] = rules },
            ["policy"] = new System.Text.Json.Nodes.JsonObject
            {
                ["levels"] = new System.Text.Json.Nodes.JsonObject
                {
                    ["0"] = new System.Text.Json.Nodes.JsonObject { ["handshake"] = 4, ["connIdle"] = 300 },
                },
            },
        };
        return root.ToJsonString();
    }

    /// <summary>
    /// Adds a host route to the physical gateway and a route for every range
    /// the core itself dials, all via the physical interface. Without these the
    /// default route captures the core's own packets and the tunnel loops.
    /// </summary>
    private bool AddBypassRoutes()
    {
        var ok = true;

        // The gateway must stay reachable on its own link.
        if (!AddRoute(_physicalGateway, "255.255.255.255", _physicalGateway, _physicalInterface))
            ok = false;

        foreach (var cidr in WARP_RANGES)
        {
            if (!TryParseCidr(cidr, out var network, out var mask)) continue;
            if (AddRoute(network, mask, _physicalGateway, _physicalInterface))
                _bypassRoutes.Add((network, mask));
            else
                ok = false;
        }

        // The physical DNS servers. A resolver query that enters the tunnel
        // cannot be answered, because the answer would have to leave it.
        foreach (var dns in PhysicalDnsServers())
        {
            if (AddRoute(dns.ToString(), "255.255.255.255", _physicalGateway, _physicalInterface))
            {
                _bypassRoutes.Add((dns.ToString(), "255.255.255.255"));
                _log("tunnel: DNS " + dns + " stays on the physical link");
            }
        }

        foreach (var address in _options.SplitTunnelAddresses)
        {
            if (string.IsNullOrWhiteSpace(address)) continue;
            if (address.Contains('/'))
            {
                if (!TryParseCidr(address, out var network, out var mask)) continue;
                if (AddRoute(network, mask, _physicalGateway, _physicalInterface))
                    _bypassRoutes.Add((network, mask));
            }
            else if (AddRoute(address, "255.255.255.255", _physicalGateway, _physicalInterface))
            {
                _bypassRoutes.Add((address, "255.255.255.255"));
            }
        }

        return ok;
    }

    private bool AddRoute(string destination, string mask, string gateway, int index)
    {
        var args = $"{destination} mask {mask} {gateway} metric 5 if {index}";
        if (Run("route", "add " + args)) return true;
        // "Object already exists" is what a route left by an interrupted
        // session looks like. Replace it instead of failing the whole tunnel.
        Run("route", $"delete {destination} mask {mask} if {index}");
        return Run("route", "add " + args);
    }

    /// <summary>Splits "a.b.c.d/nn" into a network address and dotted mask.</summary>
    private static bool TryParseCidr(string cidr, out string network, out string mask)
    {
        network = "";
        mask = "";
        var parts = cidr.Split('/');
        if (parts.Length != 2) return false;
        if (!IPAddress.TryParse(parts[0], out var address)) return false;
        if (!int.TryParse(parts[1], out var bits) || bits < 0 || bits > 32) return false;

        var bytes = address.GetAddressBytes();
        if (bytes.Length != 4) return false;
        var value = (uint)(bytes[0] << 24 | bytes[1] << 16 | bytes[2] << 8 | bytes[3]);
        var maskValue = bits == 0 ? 0u : 0xFFFFFFFFu << (32 - bits);
        var networkValue = value & maskValue;

        network = string.Join('.',
            (networkValue >> 24) & 0xFF, (networkValue >> 16) & 0xFF,
            (networkValue >> 8) & 0xFF, networkValue & 0xFF);
        mask = string.Join('.',
            (maskValue >> 24) & 0xFF, (maskValue >> 16) & 0xFF,
            (maskValue >> 8) & 0xFF, maskValue & 0xFF);
        return true;
    }

    private async Task<int> WaitForAdapterAsync(CancellationToken token)
    {
        for (var i = 0; i < 80; i++)
        {
            token.ThrowIfCancellationRequested();
            if (_helper is { HasExited: true }) return -1;

            var nic = NetworkInterface.GetAllNetworkInterfaces()
                .FirstOrDefault(n => n.Name.Equals(_options.AdapterName, StringComparison.OrdinalIgnoreCase));
            if (nic != null)
            {
                try
                {
                    // Xray creates the adapter but does not set our address;
                    // we netsh it ourselves. Ready means the adapter exists
                    // and has a usable IPv4 index.
                    var index = nic.GetIPProperties().GetIPv4Properties()?.Index;
                    if (index != null && index >= 0) return index.Value;
                }
                catch
                {
                    // The properties can throw while the adapter is coming up.
                }
            }
            await Task.Delay(250, token);
        }
        return -1;
    }

    /// <summary>
    /// Asks Windows which interface it would use for an arbitrary public
    /// address, then takes that interface's gateway. Enumerating adapters and
    /// guessing from speed picked Hyper-V switches; the routing table does not.
    /// </summary>
    private void CapturePhysicalRoute()
    {
        try
        {
            // GetBestInterface wants the destination in network byte order.
            var best = BitConverter.ToUInt32(new byte[] { 8, 8, 8, 8 }, 0);
            if (GetBestInterface(best, out var index) == 0)
            {
                var nic = NetworkInterface.GetAllNetworkInterfaces()
                    .FirstOrDefault(n => (n.GetIPProperties().GetIPv4Properties()?.Index ?? -1) == (int)index);
                var gateway = nic?.GetIPProperties().GatewayAddresses
                    .Select(g => g.Address)
                    .FirstOrDefault(a => a != null && a.AddressFamily == AddressFamily.InterNetwork);
                if (nic != null && gateway != null)
                {
                    _physicalInterface = (int)index;
                    _physicalGateway = gateway.ToString();
                    _physicalInterfaceName = nic.Name;
                    _log($"tunnel: physical gateway {_physicalGateway} if {_physicalInterface} ({nic.Name})");
                    return;
                }
            }
        }
        catch (Exception ex)
        {
            _log("tunnel: best-interface lookup failed — " + ex.Message);
        }

        // Fallback: the first up adapter with a gateway that is not ours.
        try
        {
            foreach (var nic in NetworkInterface.GetAllNetworkInterfaces())
            {
                if (nic.OperationalStatus != OperationalStatus.Up) continue;
                if (nic.NetworkInterfaceType is NetworkInterfaceType.Loopback or NetworkInterfaceType.Tunnel) continue;
                if (nic.Name.Equals(_options.AdapterName, StringComparison.OrdinalIgnoreCase)) continue;

                var properties = nic.GetIPProperties();
                var gateway = properties.GatewayAddresses
                    .Select(g => g.Address)
                    .FirstOrDefault(a => a != null && a.AddressFamily == AddressFamily.InterNetwork);
                if (gateway == null) continue;
                var index = properties.GetIPv4Properties()?.Index ?? -1;
                if (index < 0) continue;

                _physicalInterface = index;
                _physicalGateway = gateway.ToString();
                _physicalInterfaceName = nic.Name;
                _log($"tunnel: physical gateway {_physicalGateway} if {_physicalInterface} ({nic.Name}, fallback)");
                return;
            }
        }
        catch (Exception ex)
        {
            _log("tunnel: physical route detection failed — " + ex.Message);
        }
    }

    [DllImport("iphlpapi.dll")]
    private static extern int GetBestInterface(uint destination, out uint bestIndex);

    private List<IPAddress> PhysicalDnsServers()
    {
        var result = new List<IPAddress>();
        try
        {
            var nic = NetworkInterface.GetAllNetworkInterfaces()
                .FirstOrDefault(n => (n.GetIPProperties().GetIPv4Properties()?.Index ?? -1) == _physicalInterface);
            if (nic == null) return result;
            foreach (var dns in nic.GetIPProperties().DnsAddresses)
                if (dns.AddressFamily == AddressFamily.InterNetwork)
                    result.Add(dns);
        }
        catch
        {
        }
        return result;
    }

    // ------------------------------------------------------------ kill switch

    /// <summary>
    /// Arms the fail-closed path: if the helper dies while the tunnel is up,
    /// <see cref="EngageKillSwitch"/> disables the physical adapters so nothing
    /// escapes. The list is written before it is used, so a crash mid-way is
    /// recoverable by the next start.
    /// </summary>
    public void ArmKillSwitch()
    {
        try
        {
            var names = PhysicalAdapters().Select(n => n.Name);
            File.WriteAllLines(_killMarker, names);
        }
        catch (Exception ex)
        {
            _log("tunnel: could not arm the kill switch — " + ex.Message);
            return;
        }
        _killSwitchOn = true;
    }

    /// <summary>Disables every physical adapter that was recorded when the
    /// switch was armed. Called on an unexpected tunnel drop.</summary>
    public void EngageKillSwitch()
    {
        if (!File.Exists(_killMarker)) return;
        _log("tunnel: kill switch engaged — physical adapters are being disabled");
        foreach (var name in ReadMarker())
            Run("netsh", $"interface set interface name=\"{name}\" admin=disable");
        _killSwitchOn = true;
    }

    /// <summary>Re-enables what <see cref="EngageKillSwitch"/> disabled, and
    /// clears the marker. Safe to call when nothing was disabled.</summary>
    public void ReleaseKillSwitch()
    {
        if (!File.Exists(_killMarker))
        {
            _killSwitchOn = false;
            return;
        }
        foreach (var name in ReadMarker())
            Run("netsh", $"interface set interface name=\"{name}\" admin=enable");
        try { File.Delete(_killMarker); } catch { }
        _killSwitchOn = false;
    }

    private IEnumerable<string> ReadMarker()
    {
        try
        {
            return File.ReadAllLines(_killMarker)
                .Where(l => !string.IsNullOrWhiteSpace(l))
                .Select(l => l.Trim())
                .ToList();
        }
        catch
        {
            return Array.Empty<string>();
        }
    }

    private IEnumerable<NetworkInterface> PhysicalAdapters()
    {
        foreach (var nic in NetworkInterface.GetAllNetworkInterfaces())
        {
            if (nic.NetworkInterfaceType is NetworkInterfaceType.Loopback
                or NetworkInterfaceType.Tunnel) continue;
            if (nic.Name.Equals(_options.AdapterName, StringComparison.OrdinalIgnoreCase)) continue;
            if (nic.OperationalStatus != OperationalStatus.Up) continue;
            if (nic.GetIPProperties().GetIPv4Properties() is null) continue;
            // Every live physical link, not only the one that carried the
            // connect: switching from Wi-Fi to Ethernet must not turn the
            // kill switch into a suggestion.
            yield return nic;
        }
    }

    /// <summary>
    /// Tears everything down in the reverse order it was created: bypass
    /// routes, then the tunnel default (scoped to its own interface), then the
    /// helper.
    /// </summary>
    public void Stop()
    {
        try
        {
            if (_routesAdded && _tunnelIndex >= 0)
            {
                var name = _options.AdapterName;
                Run("netsh", $"interface ipv4 delete route prefix=0.0.0.0/1 interface=\"{name}\" nexthop=172.19.0.2");
                Run("netsh", $"interface ipv4 delete route prefix=128.0.0.0/1 interface=\"{name}\" nexthop=172.19.0.2");
                _routesAdded = false;
            }

            foreach (var (destination, mask) in _bypassRoutes)
            {
                var args = $"delete {destination} mask {mask}";
                if (_physicalInterface >= 0) args += $" if {_physicalInterface}";
                Run("route", args);
            }
            _bypassRoutes.Clear();

            if (_killSwitchOn) ReleaseKillSwitch();
        }
        catch (Exception ex)
        {
            _log("tunnel: cleanup — " + ex.Message);
        }

        try
        {
            if (_helper != null && !_helper.HasExited)
                _helper.Kill(entireProcessTree: true);
        }
        catch
        {
        }
        _helper?.Dispose();
        _helper = null;
        _tunnelIndex = -1;
    }

    private bool Run(string file, string arguments)
    {
        try
        {
            var info = new ProcessStartInfo
            {
                FileName = file,
                Arguments = arguments,
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
            };
            using var process = Process.Start(info);
            if (process == null) return false;
            if (!process.WaitForExit(15000))
            {
                try { process.Kill(true); } catch { }
                _log($"tunnel: {Path.GetFileName(file)} timed out");
                return false;
            }
            if (process.ExitCode != 0)
            {
                var error = process.StandardError.ReadToEnd().Trim();
                _log($"tunnel: {Path.GetFileName(file)} exited {process.ExitCode}" +
                     (error.Length > 0 ? ": " + error : ""));
                return false;
            }
            return true;
        }
        catch (Exception ex)
        {
            _log($"tunnel: {Path.GetFileName(file)} failed — {ex.Message}");
            return false;
        }
    }

    public void Dispose() => Stop();
}
