param()

$ErrorActionPreference = 'Stop'
$projectDir = $PSScriptRoot
$keyStore = Join-Path $projectDir 'mattress.p12'
$localProperties = Join-Path $projectDir 'local.properties'
$keytool = 'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe'

if (-not (Test-Path -LiteralPath $keytool)) { throw "keytool not found: $keytool" }
if (Test-Path -LiteralPath $keyStore) { throw "Release keystore already exists: $keyStore" }
if (-not (Test-Path -LiteralPath $localProperties)) { throw "local.properties not found: $localProperties" }
if (Select-String -LiteralPath $localProperties -Pattern '^MATTRESS_(STORE_PASSWORD|KEY_ALIAS|KEY_PASSWORD)=' -Quiet) {
    throw 'Release signing properties already exist; refusing to replace them.'
}

$randomBytes = New-Object byte[] 48
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($randomBytes)
$password = [Convert]::ToBase64String($randomBytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')

try {
    & $keytool -genkeypair -storetype PKCS12 -keystore $keyStore -storepass $password `
        -alias mattress -keypass $password -keyalg RSA -keysize 3072 -validity 10000 `
        -dname 'CN=MJMattress Release, O=Majia, C=CN' -noprompt
    if ($LASTEXITCODE -ne 0) { throw "keytool failed with exit code $LASTEXITCODE" }

    $properties = "`r`nMATTRESS_STORE_PASSWORD=$password`r`nMATTRESS_KEY_ALIAS=mattress`r`nMATTRESS_KEY_PASSWORD=$password`r`n"
    [System.IO.File]::AppendAllText($localProperties, $properties, [System.Text.Encoding]::ASCII)
    Write-Output "Created $keyStore and configured $localProperties. Back up both files securely."
} finally {
    $password = $null
    [Array]::Clear($randomBytes, 0, $randomBytes.Length)
}
