param([ValidateSet('Smoke','DesignRace','PublishRace','CategoryRace','Measure','Plans','SearchAB','PostListAB','PostDetailAB','DesignAB','BlogCheck','StatsCheck','MediaAB','PageMediaAB','DraftPlans','DraftMeasure','PrepareV8','MigrationCheck')][string]$Mode='Smoke',
      [ValidateRange(1025,65535)][int]$Port=18182,
      [ValidateRange(1,600)][int]$Duration=60,
      [ValidateRange(1,200)][int]$Cycles=100)
$ErrorActionPreference='Stop'
$repoDir=Split-Path -Parent $PSScriptRoot
$utf8=[Text.UTF8Encoding]::new($false)
$dbEndpoint=docker compose port postgres 5432
if ($LASTEXITCODE -or $dbEndpoint -notmatch '^127\.0\.0\.1:\d+$'){throw 'Local Compose DB required'}
$work=[IO.Directory]::CreateDirectory((Join-Path ([IO.Path]::GetTempPath()) ('noun-suite-'+[guid]::NewGuid().ToString('N')))).FullName
try {
      $init = Join-Path $work 'launch.gradle'
      $javaArgs = Join-Path $work 'java.args'
      $gradle = @'
def outputDir = initscript.sourceFile.parentFile
gradle.projectsEvaluated {
    def app = gradle.rootProject.project(':apps:api-user')
    def run = app.tasks.named('bootRun').get()
    app.tasks.register('prepareApiLaunch') {
        dependsOn run.classpath, app.tasks.named('resolveMainClassName')
        doLast {
            new File(outputDir, 'java.args').text = '-cp "' + run.classpath.asPath.replace('\\', '/') + '" ' + run.mainClass.get()
            new File(outputDir, 'java.path').setText(run.javaLauncher.get().executablePath.asFile.absolutePath, 'UTF-8')
        }
    }
}
'@
      [IO.File]::WriteAllText($init, $gradle, $utf8)
      & (Join-Path $repoDir 'gradlew.bat') -p $repoDir -I $init --no-configuration-cache :apps:api-user:prepareApiLaunch
      if ($LASTEXITCODE -ne 0) { throw 'Gradle failed to prepare api-user.' }
      $java = [IO.File]::ReadAllText((Join-Path $work 'java.path'))

    & node (Join-Path $PSScriptRoot 'api-suite.cjs') $Mode $Port $Duration $Cycles $work $java $javaArgs $dbEndpoint
    if ($LASTEXITCODE) {throw "Suite exited with code $LASTEXITCODE"}
} finally {
    $target=[IO.Path]::GetFullPath($work)
    if(([IO.Path]::GetDirectoryName($target) -eq [IO.Path]::GetTempPath().TrimEnd('\')) -and
        ([IO.Path]::GetFileName($target) -match '^noun-suite-[a-f0-9]{32}$')){
        Remove-Item -LiteralPath $target -Recurse -Force
    }
}
