; ==============================================================================
; DBCT PLAYER v4.0 - Official Windows Installer & Uninstaller Script (Inno Setup)
; Brand: DBCT Official (DBCT Tahir)
; ==============================================================================

#define MyAppName "DBCT Player"
#define MyAppVersion "4.1"
#define MyAppPublisher "DBCT Live (DBCT Tahir)"
#define MyAppExeName "DBCT_Player.exe"

[Setup]
AppId={{8D4F6A21-7C39-4E8B-9D14-DBCTPLAYER4000}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppVerName={#MyAppName} v{#MyAppVersion} (Pro Gaming & AI Edition)
AppPublisher={#MyAppPublisher}
DefaultDirName={autopf}\DBCT Player
DefaultGroupName={#MyAppName}
DisableDirPage=no
DisableProgramGroupPage=no
AllowNoIcons=yes
LicenseFile=D:\MyNewApp\DBCT_Player\LICENSE.txt
OutputDir=D:\MyNewApp\DBCT_Player\dist
OutputBaseFilename=DBCT_Player_Setup_v4.1
SetupIconFile=D:\MyNewApp\DBCT_Player\dbct_player.ico
UninstallDisplayIcon={app}\{#MyAppExeName}
UninstallDisplayName={#MyAppName} v{#MyAppVersion}
Compression=lzma2/fast
SolidCompression=yes
WizardStyle=modern
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "D:\MyNewApp\DBCT_Player\dist\DBCT_Player\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "D:\MyNewApp\DBCT_Player\LICENSE.txt"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; IconFilename: "{app}\_internal\dbct_player.ico"
Name: "{group}\Uninstall {#MyAppName}"; Filename: "{uninstallexe}"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; IconFilename: "{app}\_internal\dbct_player.ico"; Tasks: desktopicon

[Run]
Filename: "{app}\{#MyAppExeName}"; Description: "{cm:LaunchProgram,{#StringChange(MyAppName, '&', '&&')}}"; Flags: nowait postinstall skipifsilent

[UninstallDelete]
Type: filesandordirs; Name: "{app}\Downloads"
Type: filesandordirs; Name: "{app}\Snapshots"
Type: filesandordirs; Name: "{app}\yt_storage"
Type: filesandordirs; Name: "{app}\yt_cache"
Type: filesandordirs; Name: "{app}\_internal"
Type: files; Name: "{app}\theme.json"
Type: files; Name: "{app}\.dbct_write_test"
Type: filesandordirs; Name: "{localappdata}\DBCT_Player"
Type: filesandordirs; Name: "{app}"
