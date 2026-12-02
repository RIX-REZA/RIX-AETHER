using System.IO.Compression;
using System.Security.Cryptography;
using System.Text.Json;

namespace Rix.Windows.Core;

/// <summary>What the upstream release offers for the core, or why nothing was found.</summary>
public sealed record CoreRelease(
    bool Available,
    string Version,
    string AssetName,
    string AssetUrl,
    string ShaUrl,
    string PageUrl,
    string Error)
{
    public static CoreRelease None(string error = null, string page = null) =>
        new(false, "", "", "", "", page ?? "", error);
}

/// <summary>
/// Updates <c>core\aether.exe</c> straight from upstream Aether.
///
/// The core belongs to CluvexStudio/Aether, not to this repository, so the
/// check reads their newest release and the download happens inside the app:
/// no browser, no copy of the binary published on our own release page. The
/// upstream asset is a zip whose root holds <c>aether.exe</c>, which is exactly
/// the file this app runs.
///
/// Nothing is replaced on the strength of a version tag: the archive's SHA-256
/// sidecar is fetched and compared before the old binary is moved aside, and
/// the previous core is kept as <c>aether.exe.bak</c> so a bad download can be
/// undone by hand. The running core is stopped by the caller first.
///
/// Upstream publishes a Windows build for x86_64 only. On an ARM64 or x86
/// build the check answers "no core for this architecture" rather than
/// offering a file that cannot run.
/// </summary>
public static class CoreUpdate
{
    /// <summary>Where the core actually lives.</summary>
    public const string Repo = "CluvexStudio/Aether";
    public const string ReleasesBase = "https://github.com/" + Repo + "/releases";

    /// <summary>Upstream's asset name for this process architecture, or null
    /// when upstream ships no build for it.</summary>
    public static string AssetForCurrentArch()
    {
        return System.Runtime.InteropServices.RuntimeInformation.ProcessArchitecture switch
        {
            System.Runtime.InteropServices.Architecture.X64 => "aether-windows-x86_64.zip",
            _ => null,
        };
    }

    /// <summary>The version this build shipped with, for "you are up to date".</summary>
    public const string BundledVersion = "2.4.0";

    public static async Task<CoreRelease> CheckAsync(HttpClient http, CancellationToken token)
    {
        var assetName = AssetForCurrentArch();
        if (assetName == null)
            return CoreRelease.None(
                "آپ استریم برای این معماری هستهٔ ویندوز ندارد / upstream has no Windows core for this architecture",
                ReleasesBase + "/latest");

        try
        {
            using var request = new HttpRequestMessage(
                HttpMethod.Get, "https://api.github.com/repos/" + Repo + "/releases/latest");
            request.Headers.UserAgent.ParseAdd("RIX/" + UpdateCheck.Current.ToString(3));
            request.Headers.Accept.ParseAdd("application/vnd.github+json");

            using var response = await http.SendAsync(request, token);
            if (!response.IsSuccessStatusCode)
                return CoreRelease.None("GitHub: " + (int)response.StatusCode, ReleasesBase + "/latest");

            await using var stream = await response.Content.ReadAsStreamAsync(token);
            using var document = await JsonDocument.ParseAsync(stream, cancellationToken: token);
            var root = document.RootElement;
            var tag = root.TryGetProperty("tag_name", out var tagNode) ? tagNode.GetString() ?? "" : "";
            var page = root.TryGetProperty("html_url", out var pageNode)
                ? pageNode.GetString() ?? ""
                : ReleasesBase + "/latest";

            string assetUrl = null;
            if (root.TryGetProperty("assets", out var assets) && assets.ValueKind == JsonValueKind.Array)
            {
                foreach (var asset in assets.EnumerateArray())
                {
                    var name = asset.TryGetProperty("name", out var n) ? n.GetString() : null;
                    if (!string.Equals(name, assetName, StringComparison.OrdinalIgnoreCase)) continue;
                    assetUrl = asset.TryGetProperty("browser_download_url", out var u) ? u.GetString() : null;
                    break;
                }
            }

            if (string.IsNullOrEmpty(assetUrl))
                return CoreRelease.None("هستهٔ این معماری در انتشار نیست / no core asset for this architecture", page);

            var version = UpdateCheck.ParseVersion(tag);
            return new CoreRelease(true, version?.ToString(3) ?? tag.TrimStart('v', 'V'),
                assetName, assetUrl, assetUrl + ".sha256", page, null);
        }
        catch (Exception ex)
        {
            return CoreRelease.None(ex.Message, ReleasesBase + "/latest");
        }
    }

    /// <summary>
    /// Downloads, verifies and installs the core. Returns the new version.
    /// </summary>
    public static async Task<(bool Ok, string Message)> InstallAsync(
        HttpClient http, CoreRelease release, string coreDir, Action<string> log, CancellationToken token)
    {
        if (!release.Available || string.IsNullOrEmpty(release.AssetUrl))
            return (false, release.Error ?? "no core asset");

        var target = Path.Combine(coreDir, "aether.exe");
        var archive = Path.Combine(coreDir, "aether-update.zip");
        var staging = Path.Combine(coreDir, "aether.exe.new");
        var backup = Path.Combine(coreDir, "aether.exe.bak");

        try
        {
            Directory.CreateDirectory(coreDir);
            log?.Invoke("core update: downloading " + release.AssetName);

            using (var response = await http.GetAsync(release.AssetUrl, HttpCompletionOption.ResponseHeadersRead, token))
            {
                response.EnsureSuccessStatusCode();
                await using var source = await response.Content.ReadAsStreamAsync(token);
                await using var file = File.Create(archive);
                await source.CopyToAsync(file, token);
            }

            var actual = await Sha256Async(archive);
            var expected = await FetchExpectedShaAsync(http, release.ShaUrl, token);
            if (string.IsNullOrEmpty(expected))
            {
                File.Delete(archive);
                return (false, "چکیدهٔ هسته منتشر نشده / upstream published no checksum");
            }
            if (!string.Equals(actual, expected, StringComparison.OrdinalIgnoreCase))
            {
                File.Delete(archive);
                return (false, "چکیدهٔ هسته نمی‌خواند / the core checksum does not match");
            }

            ExtractCore(archive, staging);
            File.Delete(archive);

            if (File.Exists(target))
            {
                try { File.Delete(backup); } catch { }
                File.Move(target, backup);
            }
            File.Move(staging, target);
            File.WriteAllText(Path.Combine(coreDir, "aether.sha256"), actual + "  aether.exe\n");
            log?.Invoke("core update: installed " + release.Version + " (" + actual[..12] + "…)");
            return (true, release.Version);
        }
        catch (Exception ex)
        {
            try { if (File.Exists(staging)) File.Delete(staging); } catch { }
            try { if (File.Exists(archive)) File.Delete(archive); } catch { }
            return (false, ex.Message);
        }
    }

    /// <summary>
    /// Pulls <c>aether.exe</c> out of upstream's zip. The archive has a handful
    /// of entries and only one of them is the binary, so this looks for the
    /// name rather than unpacking the licence files next to it.
    /// </summary>
    private static void ExtractCore(string archive, string output)
    {
        using var zip = ZipFile.OpenRead(archive);
        var entry = zip.Entries.FirstOrDefault(e =>
            string.Equals(e.FullName, "aether.exe", StringComparison.OrdinalIgnoreCase) ||
            string.Equals(e.Name, "aether.exe", StringComparison.OrdinalIgnoreCase));
        if (entry == null)
            throw new InvalidDataException("آرشیو آپ استریم aether.exe ندارد / no aether.exe in the upstream archive");
        entry.ExtractToFile(output, overwrite: true);
    }

    private static async Task<string> FetchExpectedShaAsync(HttpClient http, string url, CancellationToken token)
    {
        if (string.IsNullOrEmpty(url)) return null;
        try
        {
            using var response = await http.GetAsync(url, token);
            if (!response.IsSuccessStatusCode) return null;
            var text = await response.Content.ReadAsStringAsync(token);
            // A sidecar is either "<hex>  <name>" or just "<hex>".
            var first = text.Trim().Split(new[] { ' ', '\t', '\n', '\r' },
                StringSplitOptions.RemoveEmptyEntries).FirstOrDefault();
            return first is { Length: 64 } ? first : null;
        }
        catch
        {
            return null;
        }
    }

    private static async Task<string> Sha256Async(string path)
    {
        await using var stream = File.OpenRead(path);
        var hash = await SHA256.HashDataAsync(stream);
        return Convert.ToHexString(hash).ToLowerInvariant();
    }
}
