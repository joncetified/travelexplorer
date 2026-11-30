$ErrorActionPreference = 'Stop'
$Host.UI.RawUI.WindowTitle = 'Firebase - Tempel kode otorisasi'
Write-Host 'Buka tautan login dari chat. Setelah Google memberi kode otorisasi, tempel di sini.'
Write-Host 'Kode tidak tampil saat ditempel. Tekan Enter setelah menempel.'
$secureCode = Read-Host 'Kode otorisasi Firebase' -AsSecureString
$pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureCode)
try {
    $authorizationCode = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    & 'C:\Program Files\nodejs\node.exe' 'C:\Users\LENOVO\AppData\Local\npm-cache\_npx\7750544ccf494d8b\node_modules\firebase-tools\lib\bin\firebase.js' login $authorizationCode
} finally {
    $authorizationCode = $null
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    $secureCode.Dispose()
}
