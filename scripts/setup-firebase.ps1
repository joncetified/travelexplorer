$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
function Firebase-Json([string[]] $Arguments) {
    $output = & npm.cmd exec --yes --package=firebase-tools@15.36.0 -- firebase @Arguments --json
    if ($LASTEXITCODE -ne 0) { throw "Firebase gagal: $($Arguments[0]). Periksa pesan di atas; jalankan kembali setelah diperbaiki." }
    return ($output -join "`n" | ConvertFrom-Json).result
}
# Login dilakukan di terminal/browser pengguna; jangan kirim kode OAuth ke chat.
& npm.cmd exec --yes --package=firebase-tools@15.36.0 -- firebase login
if ($LASTEXITCODE -ne 0) { throw 'Login Google belum selesai.' }
$statePath = '.firebase-project-id'
if (Test-Path $statePath) { $projectId = (Get-Content $statePath -Raw).Trim() }
else {
    $projectId = 'travel-explorer-' + [guid]::NewGuid().ToString('N').Substring(0,10)
    Set-Content -Path $statePath -Value $projectId -Encoding ASCII
}
$projects = Firebase-Json @('projects:list')
if (-not ($projects | Where-Object projectId -eq $projectId)) {
    Firebase-Json @('projects:create',$projectId,'--display-name','Travel Explorer') | Out-Null
}
$apps = Firebase-Json @('apps:list','ANDROID','--project',$projectId)
$app = $apps | Where-Object packageName -eq 'com.joncetified.travelexplorer' | Select-Object -First 1
if (-not $app) { $app = Firebase-Json @('apps:create','ANDROID','Travel Explorer Android','--package-name','com.joncetified.travelexplorer','--project',$projectId) }
if (-not (Test-Path 'app/google-services.json')) {
    Firebase-Json @('apps:sdkconfig','ANDROID',$app.appId,'--project',$projectId,'--out','app/google-services.json') | Out-Null
}
$databases = Firebase-Json @('firestore:databases:list','--project',$projectId)
if (-not ($databases | Where-Object name -eq "projects/$projectId/databases/(default)")) {
    Firebase-Json @('firestore:databases:create','(default)','--location','asia-southeast2','--edition','standard','--project',$projectId) | Out-Null
}
Firebase-Json @('deploy','--only','firestore:rules','--project',$projectId) | Out-Null
Write-Host "Project dan aturan Firestore siap: $projectId"
Write-Host "Aktifkan Email/Password di Authentication > Sign-in method:"
Write-Host "https://console.firebase.google.com/project/$projectId/authentication/providers"
Write-Host 'Setelah diaktifkan, build: .\gradlew.bat assembleDebug (tanpa firebaseEmulators).'
Write-Host 'Script ini tidak menghubungkan billing atau mengaktifkan paket berbayar.'
