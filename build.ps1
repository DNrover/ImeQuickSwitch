$ErrorActionPreference = 'Stop'

$ProjectDir = $PSScriptRoot
$JavaHome   = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'D:\WorkSpace\carwith-debug-20261228\tools\jdk\jdk-21.0.13.1+2' }
$SdkDir     = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { 'D:\WorkSpace\BlueFiles\.tools\sdk' }
$BuildTools = Join-Path $SdkDir 'build-tools\36.0.0'
$AndroidJar = Join-Path $SdkDir 'platforms\android-36\android.jar'

$Javac      = Join-Path $JavaHome 'bin\javac.exe'
$Keytool    = Join-Path $JavaHome 'bin\keytool.exe'
$Aapt2      = Join-Path $BuildTools 'aapt2.exe'
$D8         = Join-Path $BuildTools 'd8.bat'
$Zipalign   = Join-Path $BuildTools 'zipalign.exe'
$Apksigner  = Join-Path $BuildTools 'apksigner.bat'

$env:JAVA_HOME = $JavaHome
$env:PATH = (Join-Path $JavaHome 'bin') + ';' + $env:PATH

$BuildDir   = Join-Path $ProjectDir 'build'
$GenDir     = Join-Path $BuildDir 'gen'
$ClassesDir = Join-Path $BuildDir 'classes'
$DexDir     = Join-Path $BuildDir 'dex'
$ResFlatZip = Join-Path $BuildDir 'res.flata.zip'
$Unaligned  = Join-Path $BuildDir 'app-unaligned.apk'
$Aligned    = Join-Path $BuildDir 'app-aligned.apk'
$OutApk     = Join-Path $BuildDir 'ImeQuickSwitch.apk'
$Keystore   = Join-Path $ProjectDir 'debug.keystore'

if (Test-Path $BuildDir) { Remove-Item -Recurse -Force $BuildDir }
New-Item -ItemType Directory -Force -Path $GenDir, $ClassesDir, $DexDir | Out-Null

Write-Host '[1/6] Compiling resources with aapt2...'
& $Aapt2 compile --dir (Join-Path $ProjectDir 'res') -o $ResFlatZip
if ($LASTEXITCODE) { throw "aapt2 compile failed ($LASTEXITCODE)" }

Write-Host '[2/6] Linking resources & generating R.java...'
& $Aapt2 link `
    -I $AndroidJar `
    --manifest (Join-Path $ProjectDir 'AndroidManifest.xml') `
    --java $GenDir `
    -o $Unaligned `
    $ResFlatZip
if ($LASTEXITCODE) { throw "aapt2 link failed ($LASTEXITCODE)" }

Write-Host '[3/6] Compiling Java sources...'
$JavaFiles = @(
    Get-ChildItem -Path $GenDir -Recurse -Filter '*.java' | ForEach-Object FullName
    Get-ChildItem -Path (Join-Path $ProjectDir 'src') -Recurse -Filter '*.java' | ForEach-Object FullName
)
& $Javac -encoding UTF-8 -source 17 -target 17 -classpath $AndroidJar -d $ClassesDir @JavaFiles
if ($LASTEXITCODE) { throw "javac failed ($LASTEXITCODE)" }

Write-Host '[4/6] Dexing classes with d8...'
$ClassFiles = Get-ChildItem -Path $ClassesDir -Recurse -Filter '*.class' | ForEach-Object FullName
& $D8 --min-api 29 --lib $AndroidJar --output $DexDir @ClassFiles
if ($LASTEXITCODE) { throw "d8 failed ($LASTEXITCODE)" }

Write-Host '[5/6] Packaging classes.dex and aligning APK...'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open($Unaligned, [System.IO.Compression.ZipArchiveMode]::Update)
try {
    foreach ($dex in (Get-ChildItem -Path $DexDir -Filter '*.dex')) {
        [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
            $zip, $dex.FullName, $dex.Name, [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
    }
} finally {
    $zip.Dispose()
}

& $Zipalign -f -p 4 $Unaligned $Aligned
if ($LASTEXITCODE) { throw "zipalign failed ($LASTEXITCODE)" }

Write-Host '[6/6] Signing APK...'
if (-not (Test-Path $Keystore)) {
    & $Keytool -genkeypair -v -keystore $Keystore -storepass android -alias androiddebugkey `
        -keypass android -keyalg RSA -keysize 2048 -validity 10000 `
        -dname 'CN=ImeQuickSwitch,OU=Local,O=Local,L=Local,ST=Local,C=CN' | Out-Null
    if ($LASTEXITCODE) { throw "keytool failed ($LASTEXITCODE)" }
}

& $Apksigner sign --ks $Keystore --ks-pass pass:android --key-pass pass:android --out $OutApk $Aligned
if ($LASTEXITCODE) { throw "apksigner failed ($LASTEXITCODE)" }

Write-Host "Build succeeded: $OutApk"
Get-Item $OutApk | Select-Object FullName, Length
