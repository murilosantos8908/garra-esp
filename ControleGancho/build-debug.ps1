param(
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Jdk = $env:JAVA_HOME
)
$ErrorActionPreference = "Stop"
if (!$Sdk) { $Sdk = "C:\Temp\Android\sdk" }
if (!$Jdk) { $Jdk = "C:\Program Files\Android\Android Studio\jbr" }
$env:JAVA_HOME = $Jdk
$env:PATH = "$Jdk\bin;$env:PATH"
$bt = Join-Path $Sdk 'build-tools\36.1.0'
$platform = Join-Path $Sdk 'platforms\android-36\android.jar'
function Run([string]$program, [string[]]$arguments) {
    & $program @arguments
    if ($LASTEXITCODE -ne 0) { throw "Falha em $program ($LASTEXITCODE)" }
}
Push-Location $PSScriptRoot
try {
    $work = Join-Path $PSScriptRoot ("build\work-" + [guid]::NewGuid())
    $classes = Join-Path $work 'classes'
    $dex = Join-Path $work 'dex'
    New-Item -Type Directory -Force $classes,$dex | Out-Null
    $sources = @(Get-ChildItem src\main\java -Recurse -Filter *.java | ForEach-Object FullName)
    Run "$Jdk\bin\javac.exe" (@('-encoding','UTF-8','-source','8','-target','8','-bootclasspath',"$platform;$bt\core-lambda-stubs.jar",'-d',$classes) + $sources)
    $jar = Join-Path $work 'code.jar'
    Run "$Jdk\bin\jar.exe" @('cf',$jar,'-C',$classes,'.')
    Run "$Jdk\bin\java.exe" @('-cp',"$bt\lib\d8.jar",'com.android.tools.r8.D8','--min-api','23','--lib',$platform,'--output',$dex,$jar)
    $apk = Join-Path $work 'unsigned.apk'
    $resources = Join-Path $work 'resources.zip'
    Run "$bt\aapt2.exe" @('compile','--dir','src/main/res','-o',$resources)
    Run "$bt\aapt2.exe" @('link','-I',$platform,'--manifest','src/main/AndroidManifest.xml','--debug-mode','-o',$apk,$resources)
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::Open($apk,'Update')
    try {
        [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip,"$dex\classes.dex",'classes.dex') | Out-Null
    } finally { $zip.Dispose() }
    $aligned = Join-Path $work 'aligned.apk'
    Run "$bt\zipalign.exe" @('-f','4',$apk,$aligned)
    $key = Join-Path $PSScriptRoot 'build\debug.keystore'
    if (!(Test-Path $key)) {
        Run "$Jdk\bin\keytool.exe" @('-genkeypair','-keystore',$key,'-storepass','android','-keypass','android','-alias','androiddebugkey','-dname','CN=Android Debug','-keyalg','RSA','-keysize','2048','-validity','10000')
    }
    $out = Join-Path $PSScriptRoot 'ControleGancho-debug.apk'
    Run "$Jdk\bin\java.exe" @('-jar',"$bt\lib\apksigner.jar",'sign','--ks',$key,'--ks-pass','pass:android','--v4-signing-enabled','false','--out',$out,$aligned)
    Run "$Jdk\bin\java.exe" @('-jar',"$bt\lib\apksigner.jar",'verify','--verbose',$out)
    Write-Output $out
} finally { Pop-Location }
