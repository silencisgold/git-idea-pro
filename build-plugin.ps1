param(
 [string]$IdeHome = 'D:\IntelliJ IDEA 2024.1.3',
 [string]$JdkHome = 'C:\Program Files\Java\jdk-17',
 [switch]$VerifyOnly
)
$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
$ideRoot = (Resolve-Path -LiteralPath $IdeHome).Path
$javac = Join-Path $JdkHome 'bin\javac.exe'
$jar = Join-Path $JdkHome 'bin\jar.exe'
if (!(Test-Path -LiteralPath $javac)) { throw '请通过 -JdkHome 指定 JDK 17 或更新版本的路径。' }
if (!(Test-Path -LiteralPath (Join-Path $ideRoot 'lib\app.jar'))) { throw 'IdeHome 必须指向 IntelliJ IDEA 或其他 JetBrains IDE 安装根目录。' }
$buildRoot = Join-Path $projectRoot 'build'
$stage = Join-Path $buildRoot ('stage-' + [Guid]::NewGuid().ToString('N'))
$classes = Join-Path $stage 'classes'
New-Item -ItemType Directory -Force -Path $classes | Out-Null
$sources = @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'src\main\java') -Filter '*.java' -Recurse | ForEach-Object FullName)
$classPath = Join-Path $ideRoot 'lib\*'
& $javac --release 17 -encoding UTF-8 -cp $classPath -d $classes @sources
if ($LASTEXITCODE -ne 0) { throw '插件源码编译失败。' }
Copy-Item -Path (Join-Path $projectRoot 'src\main\resources\*') -Destination $classes -Recurse -Force
$testSources = @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'tests') -Filter '*.java' -Recurse | ForEach-Object FullName)
if ($testSources.Count -gt 0) {
 & $javac --release 17 -encoding UTF-8 -cp $classes -d $classes @testSources
 if ($LASTEXITCODE -ne 0) { throw '测试源码编译失败。' }
 & (Join-Path $JdkHome 'bin\java.exe') -ea -cp $classes icu.silencis.git.EngineTest
 if ($LASTEXITCODE -ne 0) { throw 'Git 集成测试失败。' }
 # Tests have their own package output so never ship them.
 Remove-Item -LiteralPath (Join-Path $classes 'icu\silencis\git\EngineTest.class') -ErrorAction SilentlyContinue
}
if ($VerifyOnly) { Write-Output "编译及测试通过：$classes"; exit 0 }
$pluginDir = Join-Path $stage 'git-graphical-tools'
$lib = Join-Path $pluginDir 'lib'
New-Item -ItemType Directory -Force -Path $lib | Out-Null
& $jar --create --file (Join-Path $lib 'git-graphical-tools-1.0.0.jar') -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'JAR 打包失败。' }
$dist = Join-Path $buildRoot 'distributions'
New-Item -ItemType Directory -Force -Path $dist | Out-Null
$zip = Join-Path $dist 'git-graphical-tools-1.0.0.zip'
# ZIP entry names must use forward slashes, including on Windows.
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [IO.Compression.ZipFile]::Open($zip + '.tmp', [IO.Compression.ZipArchiveMode]::Create)
try {
 [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive,
  (Join-Path $lib 'git-graphical-tools-1.0.0.jar'),
  'git-graphical-tools/lib/git-graphical-tools-1.0.0.jar') | Out-Null
} finally { $archive.Dispose() }
Move-Item -LiteralPath ($zip + '.tmp') -Destination $zip -Force
Write-Output "安装包：$zip"

