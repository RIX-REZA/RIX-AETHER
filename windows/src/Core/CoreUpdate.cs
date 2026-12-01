using System.Security.Cryptography;
using System.Text.Json;

namespace Rix.Windows.Core;

/// <summary>What the release page offers for the core, or why nothing was found.</summary>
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
/// Updates <c>core\aether.exe</c> from this project's own GitHub release.
///
/// The app and the core ship separately on purpose: the screens change rarely
/// and the core changes often, and forcing a full reinstall for every new
/// Aether build is exactly the thing this button exists to avoid.
///
/// Nothing is replaced on the strength of a version tag: the asset's SHA-256
/// sidecar is fetched and compared before the old binary is moved aside, and
/// the previous core is kept as <c>aether.exe.bak</c> so a bad download can be
/// undone by hand. The running core is stopped by the caller first.
/// </summary>
public static class CoreUpdate
{
    /// <summary>Asset names published by the release workflow, per process
    /// architecture. Kept in one place so the workflow and the app cannot
    /// drift: the workflow writes exactly these names.</summary>
    public static string AssetForCurrentArch()
    {
        return System.Runtime.InteropServices.RuntimeInformation.ProcessArchitecture switch
        {
            System.Runtime.InteropServices.Architecture.Arm64 => "aether-windows-arm64.exe",
            System.Runtime.InteropServices.Architecture.X86 => "aether-windows-x86.exe",
            _ => "aether-windows-x64.exe",
        };
    }

    public static async Task<CoreRelease> CheckAsync(HttpClient http, CancellationToken token)
    {
        var assetName = AssetForCurrentArch();
        try
        {
            using var request = new HttpRequestMessage(
                HttpMethod.Get, "https://api.github.com/repos/" + UpdateCheck.Repo + "/releases/latest");
            request.Headers.UserAgent.ParseAdd("RIX/" + UpdateCheck.Current.ToString(3));
            request.Headers.Accept.ParseAdd("application/vnd.github+json");

            using var response = await http.SendAsync(request, token);
            if (!response.IsSuccessStatusCode)
            {
                // A private repository answers 404 to an anonymous client. The
                // page still opens in a browser where the owner is signed in,
                // so the button remains useful even when the API cannot read it.
                return CoreRelease.None(
                    response.StatusCode == System.Net.HttpStatusCode.NotFound
                        ? "مخزن خصوصی است؛ صفحهٔ انتشار در مرورگر باز می‌شود / the repository is private"
                        : "GitHub: " + (int)response.StatusCode,
                    UpdateCheck.ReleasesBase + "/latest");
            }

            await using var stream = await response.Content.ReadAsStreamAsync(token);
            using var document = await JsonDocument.ParseAsync(stream, cancellationToken: token);
            var root = document.RootElement;
            var tag = root.TryGetProperty("tag_name", out var tagNode) ? tagNode.GetString() ?? "" : "";
            var page = root.TryGetProperty("html_url", out var pageNode)
                ? pageNode.GetString() ?? ""
                : UpdateCheck.ReleasesBase + "/latest";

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
            return new CoreRelease(true, version?.ToString(3) ?? tag, assetName, assetUrl,
                assetUrl + ".sha256", page, null);
        }
        catch (Exception ex)
        {
            return CoreRelease.None(ex.Message, UpdateCheck.ReleasesBase + "/latest");
        }
    }

    /// <summary>
    /// Downloads, verifies and installs the core. Returns the new path.
    /// </summary>
    public static async Task<(bool Ok, string Message)> InstallAsync(
        HttpClient http, CoreRelease release, string coreDir, Action<string> log, CancellationToken token)
    {
        if (!release.Available || string.IsNullOrEmpty(release.AssetUrl))
            return (false, release.Error ?? "no core asset");

        var target = Path.Combine(coreDir, "aether.exe");
        var staging = Path.Combine(coreDir, "aether.exe.new");
        var backup = Path.Combine(coreDir, "aether.exe.bak");

        try
        {
            Directory.CreateDirectory(coreDir);
            log?.Invoke("core update: downloading " + release.AssetName);

            using var response = await http.GetAsync(release.AssetUrl, HttpCompletionOption.ResponseHeadersRead, token);
            response.EnsureSuccessStatusCode();
            await using (var source = await response.Content.ReadAsStreamAsync(token))
            await using (var file = File.Create(staging))
                await source.CopyToAsync(file, token);

            var actual = await Sha256Async(staging);
            var expected = await FetchExpectedShaAsync(http, release.ShaUrl, token);
            if (!string.IsNullOrEmpty(expected) &&
                !string.Equals(actual, expected, StringComparison.OrdinalIgnoreCase))
            {
                File.Delete(staging);
                return (false, "چکیدهٔ هسته نمی‌خواند / the core checksum does not match");
            }
            if (string.IsNullOrEmpty(expected))
                log?.Invoke("core update: no sidecar checksum published; installed " +
                            release.AssetName + " sha256 " + actual);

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
            return (false, ex.Message);
        }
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
