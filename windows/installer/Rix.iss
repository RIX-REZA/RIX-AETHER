; RIX for Windows — the installer.
;
; What it does, in the order it matters:
;   1. Puts the app and the core somewhere the user can write to, so no step
;      needs an administrator prompt and nothing has to be elevated to run.
;   2. Checks for the WebView2 runtime and installs it silently if it is not
;      already there, because without it the app has no interface. Windows 11
;      and updated Windows 10 already have it, so this is usually a no-op.
;      The bootstrapper travels inside this installer: Inno Setup has no
;      download function of its own, and a setup that fetches an executable
;      before it can draw its first page is a setup that fails on the networks
;      this app exists for.
;   3. On uninstall, closes a running RIX and hands the machine's proxy settings
;      back, so removing the app cannot leave a browser pointing at a port
;      nobody serves.
;
; Deliberately not done: no driver, no service, no TAP adapter. The app runs as
; the user and configures the per-user proxy. That is what makes the install
; finish in seconds and stay finished.

#define AppName "RIX"
; Must match <Version> in Rix.Windows.csproj: one is what Apps & Features
; shows, the other is what the app's own About screen reports.
#define AppVersion "1.0.10"
#define AppPublisher "RIX"
#define AppExe "RIX.exe"

; The release pipeline compiles this one script twice: once for Windows 10
; (1809+) and once for Windows 11 (22000+). Both installers share the same
; AppId, so the newer one upgrades the older one in place. The defaults below
; keep a plain `ISCC Rix.iss` producing exactly the single installer it did
; before, which is what windows-rix.yml still expects.
#ifndef OutputBaseFilename
#define OutputBaseFilename "RIX-Setup-" + AppVersion
#endif
#ifndef MinWindows
#define MinWindows "10.0.17763"
#endif
; Per-architecture builds pass the matching identifiers. The defaults keep the
; historical x64 installer byte-for-byte compatible with windows-rix.yml.
#ifndef AllowedArch
#define AllowedArch "x64compatible"
#endif
#ifndef Install64BitMode
#define Install64BitMode "x64compatible"
#endif
; build.ps1 publishes per architecture into windows\publish\<rid>. The default
; keeps the older single-architecture workflow, which publishes to windows\publish.
#ifndef PublishDir
#define PublishDir "..\publish"
#endif

[Setup]
AppId={{7A1C3E52-5F4B-4E0A-9E31-2B7D9C4A6F18}
AppName={#AppName}
AppVersion={#AppVersion}
AppPublisher={#AppPublisher}
DefaultDirName={autopf}\{#AppName}
DefaultGroupName={#AppName}
DisableProgramGroupPage=yes
; Per-user install: no UAC prompt, and the core is allowed to write its identity
; file beside itself.
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
OutputBaseFilename={#OutputBaseFilename}
OutputDir=..\dist
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed={#AllowedArch}
; 64-bit install mode is only meaningful on a 64-bit Windows: per the Inno
; Setup docs this directive must never name a mode a 32-bit Windows can
; match, so for the x86 installer the value is passed empty and the whole
; line is left out (an omitted directive is the 32-bit install mode).
#if Install64BitMode != ""
ArchitecturesInstallIn64BitMode={#Install64BitMode}
#endif
UninstallDisplayIcon={app}\{#AppExe}
UninstallDisplayName={#AppName}
MinVersion={#MinWindows}
SetupLogging=yes
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"
; Vendored in this folder rather than taken from the compiler: Inno Setup ships
; about thirty official translations and Farsi is not one of them, so
; "compiler:Languages\Farsi.isl" would simply fail to compile. This copy is the
; community translation from jrsoftware/issrc, kept unedited apart from the BOM.
Name: "farsi"; MessagesFile: "Farsi.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; Flags: unchecked
Name: "startup"; Description: "اجرا با ویندوز / Start with Windows"; Flags: unchecked

[Files]
Source: "{#PublishDir}\{#AppExe}"; DestDir: "{app}"; Flags: ignoreversion
; The core, and the Psiphon client it spawns for the BETA chain. The
; `pt` folder name is not decoration: the core looks for the binary there.
Source: "{#PublishDir}\core\aether.exe"; DestDir: "{app}\core"; Flags: ignoreversion
; The integrity sidecar the launcher checks before it will run the core. It is
; generated in CI from the exact verified aether.exe (CoreIntegrity), so the
; installer always ships the verified binary and a corrupted or replaced core
; is diagnosed instead of launched.
Source: "{#PublishDir}\core\aether.sha256"; DestDir: "{app}\core"; Flags: ignoreversion
; The core, and the Psiphon client it spawns for the BETA chain. The
; `pt` folder name is not decoration: the core looks for the binary there.
; Upstream Psiphon binaries exist for x64 only, so on the x86 and ARM64
; installers these entries are skipped and the app reports the mode
; unavailable rather than shipping a broken Psiphon chain.
Source: "{#PublishDir}\core\pt\psiphon-tunnel-core.exe"; DestDir: "{app}\core\pt"; Flags: ignoreversion skipifsourcedoesntexist
Source: "{#PublishDir}\core\pt\lyrebird.exe"; DestDir: "{app}\core\pt"; Flags: ignoreversion skipifsourcedoesntexist
Source: "{#PublishDir}\core\LICENSES\*"; DestDir: "{app}\core\LICENSES"; Flags: ignoreversion recursesubdirs skipifsourcedoesntexist
; Full Tunnel is optional by design: when the build carries the helper and
; Wintun, they are installed and the mode becomes selectable. When it does not,
; the app reports the mode unavailable instead of silently installing a broken
; adapter path.
Source: "{#PublishDir}\core\RIX-Tunnel.exe"; DestDir: "{app}\core"; Flags: ignoreversion skipifsourcedoesntexist
Source: "{#PublishDir}\core\hev-socks5-tunnel.exe"; DestDir: "{app}\core"; Flags: ignoreversion skipifsourcedoesntexist
Source: "{#PublishDir}\core\wintun.dll"; DestDir: "{app}\core"; Flags: ignoreversion skipifsourcedoesntexist
Source: "{#PublishDir}\core\msys-2.0.dll"; DestDir: "{app}\core"; Flags: ignoreversion skipifsourcedoesntexist
; Carried, not fetched: see the header. Setup clears {tmp} on its own, so it
; needs no flag here -- and deleteafterinstall would be wrong, because it can
; run before [Run] has had the chance to use the file it deletes.
Source: "{#PublishDir}\MicrosoftEdgeWebview2Setup.exe"; DestDir: "{tmp}"

[Icons]
Name: "{group}\{#AppName}"; Filename: "{app}\{#AppExe}"
Name: "{group}\حذف {#AppName}"; Filename: "{uninstallexe}"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\{#AppExe}"; Tasks: desktopicon
Name: "{userstartup}\{#AppName}"; Filename: "{app}\{#AppExe}"; Parameters: "--tray --connect"; Tasks: startup

[Run]
; The WebView2 runtime, only when it is genuinely absent. A machine that
; already has it -- every Windows 11, and Windows 10 with Edge updates -- skips
; this entirely, which is what keeps the common install quick.
Filename: "{tmp}\MicrosoftEdgeWebview2Setup.exe"; Parameters: "/silent /install"; \
  StatusMsg: "نصب WebView2 / installing the WebView2 runtime..."; \
  Check: NeedsWebView2; Flags: waituntilterminated

Filename: "{app}\{#AppExe}"; Description: "{cm:LaunchProgram,{#AppName}}"; \
  Flags: nowait postinstall skipifsilent

[UninstallRun]
; Close RIX first: a running copy holds the core open, and it also owns the
; machine's proxy setting, which it puts back as it goes.
Filename: "{cmd}"; Parameters: "/c taskkill /IM {#AppExe} /F"; \
  Flags: runhidden; RunOnceId: "CloseRix"

[UninstallDelete]
; Everything the app wrote under its own directory. The identity file and the
; Psiphon data live in %APPDATA%\RIX and are deliberately left behind: a
; reinstall keeps its registered device rather than asking Cloudflare again.
Type: filesandordirs; Name: "{app}\core"

[Code]
const
  WebView2Key = 'SOFTWARE\Microsoft\EdgeUpdate\Clients\{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}';

function WebView2Version(): String;
var
  Value: String;
begin
  Value := '';
  // Per-user first, then per-machine: the runtime is installed one way or the
  // other depending on how it arrived.
  if not RegQueryStringValue(HKCU, WebView2Key, 'pv', Value) then
    RegQueryStringValue(HKLM, WebView2Key, 'pv', Value);
  Result := Value;
end;

function NeedsWebView2(): Boolean;
begin
  Result := WebView2Version() = '';
end;

