#requires -Version 7.0
param(
    [string] $SdkRoot = $env:ANDROID_HOME,
    [string] $GradleZip,
    [switch] $PrepareOnly,
    [switch] $Offline
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$project = Split-Path $PSScriptRoot -Parent
$work = Join-Path $project '.build'
$upstream = Join-Path $work 'upstream'
$revision = '450dc063e36ed3cca93ed97d18fbd4a9a4c2f062'
$remote = 'https://github.com/keiyoushi/extensions-source.git'
$modulePath = 'src/ru/sovamanga'

if (!(Test-Path -LiteralPath $upstream)) {
    if ($Offline) { throw 'В автономном режиме нужен подготовленный .build/upstream.' }
    New-Item -ItemType Directory -Force $work | Out-Null
    git clone --sparse --filter=blob:none --no-checkout --depth=1 $remote $upstream
}
if ((git -C $upstream remote get-url origin) -ne $remote) {
    throw 'Рабочая папка содержит другой репозиторий.'
}
$checkout = git -C $upstream rev-parse HEAD
$sparsePaths = @(git -C $upstream sparse-checkout list)
$requiredPaths = @('common', 'compiler', 'core', 'docs', 'gradle', 'lib', 'lib-multisrc', 'lint-rules', 'stub')
if ($checkout -ne $revision -or @($requiredPaths | Where-Object { $_ -notin $sparsePaths }).Count -gt 0) {
    if ($Offline) { throw 'В рабочей папке отсутствует нужный коммит или часть его файлов.' }
    git -C $upstream sparse-checkout set --cone @requiredPaths
    if ($checkout -ne $revision) { git -C $upstream fetch --depth=1 origin $revision }
    git -C $upstream checkout --detach $revision
}
if (git -C $upstream status --porcelain --untracked-files=no) {
    throw 'В отслеживаемых исходниках Keiyoushi есть локальные изменения.'
}

$moduleParent = Split-Path (Join-Path $upstream $modulePath) -Parent
New-Item -ItemType Directory -Force $moduleParent | Out-Null
Copy-Item -LiteralPath (Join-Path $project $modulePath) -Destination $moduleParent -Recurse -Force
if ($PrepareOnly) { return }

if (!$env:JAVA_HOME -or !(Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin/javac.exe'))) {
    throw 'Укажите JAVA_HOME для JDK 17.'
}
if (!$SdkRoot -or !(Test-Path -LiteralPath (Join-Path $SdkRoot 'platforms/android-37.0/android.jar')) -or
    !(Test-Path -LiteralPath (Join-Path $SdkRoot 'build-tools/36.0.0/apksigner.bat')) -or
    !(Test-Path -LiteralPath (Join-Path $SdkRoot 'platform-tools/adb.exe'))) {
    throw 'Укажите SDK с платформой 37.0, Build-Tools 36.0.0 и Platform-Tools.'
}
if (!(Test-Path -LiteralPath (Join-Path $upstream 'signingkey.jks')) -or
    !$env:ALIAS -or !$env:KEY_STORE_PASSWORD -or !$env:KEY_PASSWORD) {
    throw 'Укажите локальное хранилище и параметры подписи релиза.'
}
if (!$GradleZip -or (Get-FileHash -LiteralPath $GradleZip -Algorithm SHA256).Hash -ne
    'b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b') {
    throw 'Требуется архив Gradle 9.9.4 bin с опубликованным SHA-256.'
}

$gradle = Join-Path $work 'gradle-9.9.4/bin/gradle.bat'
if (!(Test-Path -LiteralPath $gradle)) {
    Expand-Archive -LiteralPath $GradleZip -DestinationPath $work
}
$env:ANDROID_HOME = (Resolve-Path -LiteralPath $SdkRoot).Path
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:ANDROID_USER_HOME = Join-Path $work 'android-user'
$env:GRADLE_USER_HOME = Join-Path $work 'gradle-user'
$tempDir = Join-Path $work 'tmp'
New-Item -ItemType Directory -Force $tempDir | Out-Null
$env:JDK_JAVA_OPTIONS = '-Djdk.net.unixdomain.tmpdir="' + $tempDir + '"'
$gradleArgs = @(
    '--no-daemon', '--no-configuration-cache', '--max-workers=3',
    '-Dorg.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8',
    '-Pkotlin.compiler.execution.strategy=in-process',
    ':src:ru:sovamanga:assembleRelease', ':src:ru:sovamanga:lintRelease'
)
if ($Offline) { $gradleArgs += '--offline' }
& $gradle -p $upstream @gradleArgs
