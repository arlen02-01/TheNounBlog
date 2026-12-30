param(
      [Parameter(Mandatory = $true)]
      [string]$Path,

      [int]$Port = 8081
  )

  $baseUrl = "http://127.0.0.1:$Port"
  $route = ($Path -split '\?', 2)[0]
  $apiName = ($route -replace '[^a-zA-Z0-9]+', '-').Trim('-').ToLowerInvariant()
  if (-not $apiName) {
      $apiName = 'root'
  }

  $resultsRoot = Join-Path $PSScriptRoot 'results'
  $resultDir = Join-Path $resultsRoot $apiName
  New-Item -ItemType Directory -Path $resultDir -Force -ErrorAction Stop | Out-Null

  $lastNumber = Get-ChildItem -LiteralPath $resultDir -File -Filter '*.txt' |
      Where-Object { $_.BaseName -match '^\d+$' } |
      ForEach-Object { [int]$_.BaseName } |
      Measure-Object -Maximum

  $nextNumber = [int]$lastNumber.Maximum + 1
  while ($true) {
      $reportPath = Join-Path $resultDir ('{0:D3}.txt' -f $nextNumber)
      try {
          [System.IO.File]::Open($reportPath, [System.IO.FileMode]::CreateNew).Dispose()
          break
      }
      catch [System.IO.IOException] {
          if (-not [System.IO.File]::Exists($reportPath)) {
              throw
          }
          $nextNumber++
      }
  }
  $utf8 = [System.Text.UTF8Encoding]::new($false)

  [System.IO.File]::WriteAllLines($reportPath, @(
      "Measured at: $(Get-Date -Format o)"
      "API: $baseUrl$Path"
  ), $utf8)

  $repoDir = Split-Path -Parent $PSScriptRoot
  $appDir = Join-Path $repoDir 'apps\api-user'
  $servers = [System.Collections.Generic.List[System.Diagnostics.Process]]::new()
  $work = $null

  function Test-ApiPort([int]$Number) {
      $client = [Net.Sockets.TcpClient]::new()
      try {
          $client.Connect('127.0.0.1', $Number)
          return $true
      }
      catch [Net.Sockets.SocketException] { return $false }
      finally { $client.Dispose() }
  }

  function Start-TestApi([int]$Number) {
      $log = Join-Path $work "$Number.log"
      $arguments = @(('"@' + $javaArgs + '"'), "--server.port=$Number", '--server.address=127.0.0.1')
      $jdbc = 'jdbc:postgresql'
      if ($Number -eq $Port) {
          $arguments += '--spring.profiles.active=p6spy'
          $jdbc = 'jdbc:p6spy:postgresql'
      }
      $arguments += "--spring.datasource.url=${jdbc}://$dbEndpoint/thenounblog_benchmark"
      Write-Host "Starting api-user on $Number..."
      $process = Start-Process -FilePath $java -ArgumentList $arguments -WorkingDirectory $appDir `
          -WindowStyle Hidden -PassThru -RedirectStandardOutput $log -RedirectStandardError "$log.err" -ErrorAction Stop
      $servers.Add($process)
      $deadline = [DateTime]::UtcNow.AddSeconds(120)
      while ([DateTime]::UtcNow -lt $deadline) {
          if ($process.HasExited) {
              throw "api-user on $Number exited with code $($process.ExitCode). Check PostgreSQL and run :apps:api-user:bootRun for diagnostics."
          }
          if ((Select-String -LiteralPath $log -SimpleMatch 'Started ApiUserApplication' -Quiet) -and (Test-ApiPort $Number)) {
              return
          }
          Start-Sleep -Milliseconds 500
      }
      throw "Timed out waiting for api-user on $Number."
  }

  function Confirm-PostAggregation {
      $deadline = [DateTime]::UtcNow.AddSeconds(120)
      do {
          $ready = "SELECT last_aggregation_date = (now() AT TIME ZONE 'Asia/Seoul')::date - 1 FROM aggregation_status WHERE aggregation_type = 'POST_VIEW';" |
              docker compose exec -T postgres sh -c 'psql -X -qAt -v ON_ERROR_STOP=1 -U $POSTGRES_USER -d thenounblog_benchmark'
          if ($LASTEXITCODE -ne 0) { throw 'Cannot read benchmark aggregation status.' }
          if ($ready -eq 't') { break }
          if ($servers[1].HasExited -or [DateTime]::UtcNow -ge $deadline) {
              throw 'Initial aggregation did not finish. Measurement cancelled.'
          }
          Start-Sleep -Milliseconds 500
      } while ($true)

      $verify = @'
SET TIME ZONE 'Asia/Seoul';
WITH expected AS (
    SELECT post_id,
           SUM(CASE WHEN stat_date >= CURRENT_DATE - 6 THEN page_view_count ELSE 0 END) AS views_6d,
           SUM(CASE WHEN stat_date >= CURRENT_DATE - 29 THEN page_view_count ELSE 0 END) AS views_29d,
           SUM(page_view_count) AS views_all
    FROM post_daily_stats WHERE stat_date < CURRENT_DATE GROUP BY post_id
), recent AS (
    SELECT stat_date, post_id, page_view_count FROM post_daily_stats
    WHERE stat_date BETWEEN CURRENT_DATE - 29 AND CURRENT_DATE - 1
)
SELECT 'summary_mismatches', count(*) FROM expected e FULL JOIN post_view_summary s USING (post_id)
WHERE (e.views_6d, e.views_29d, e.views_all) IS DISTINCT FROM (s.views_6d, s.views_29d, s.views_all)
UNION ALL
SELECT 'history_mismatches', count(*) FROM recent r FULL JOIN post_view_aggregation_history h USING (stat_date, post_id)
WHERE r.page_view_count IS DISTINCT FROM h.page_view_count
UNION ALL SELECT 'summary_rows', count(*) FROM post_view_summary
UNION ALL SELECT 'history_rows', count(*) FROM post_view_aggregation_history;
ANALYZE post_view_summary;
ANALYZE post_view_aggregation_history;
ANALYZE aggregation_status;
'@
      $checks = $verify | docker compose exec -T postgres sh -c 'psql -X -qAt -v ON_ERROR_STOP=1 -U $POSTGRES_USER -d thenounblog_benchmark'
      if ($LASTEXITCODE -ne 0) { throw 'Benchmark aggregation check failed.' }
      [IO.File]::AppendAllLines($reportPath, [string[]](@('', '[Aggregation]') + $checks), $utf8)
      if ($checks -notcontains 'summary_mismatches|0' -or $checks -notcontains 'history_mismatches|0') {
          throw 'Aggregation mismatch. Measurement cancelled.'
      }
  }

  function Get-PopularPostPlan([string[]]$Statements, [string]$Period, [datetime]$EndDate) {
      # Only replay the recommendation SELECT with its known date bindings.
      if ($Statements.Count -ne 1 -or $Statements[0] -notmatch '^\d+ms \| statement \|\s+((?:SELECT|WITH)\s+.+)$') {
          throw 'Expected one popular-post SELECT in the P6Spy log.'
      }
      $sql = $Matches[1].Trim()
      $bindings = [regex]::Matches($sql, '\?').Count
      $summary = $bindings -eq 2 -and $sql -match '^WITH\s+requested\s+AS\s*\(\s*SELECT\s+CAST\(\? AS date\) AS start_date,\s*CAST\(\? AS date\) AS end_date' -and
          $sql -match '\bpost_view_summary\b'
      if ($sql -match '[;\\]|--|/\*' -or $sql -notmatch '\bpost_daily_stats\b' -or
          $sql -notmatch '\bLIMIT\s+5(?=\s|\)|$)' -or (-not $summary -and ($sql -notmatch 'CAST\(\? AS date\) IS NULL\s+OR (\w+\.)?stat_date >= CAST\(\? AS date\)\)\s+AND (\w+\.)?stat_date <= \?' -or
          $bindings -ne 3))) {
          throw 'Unexpected popular-post SQL or date bindings. Review the plan collector.'
      }
      $days = @{ TODAY = 1; LAST_7_DAYS = 7; LAST_30_DAYS = 30; ALL_TIME = 0 }
      if (-not $days.ContainsKey($Period)) { throw "Unknown period: $Period" }
      $from = 'NULL'
      if ($days[$Period]) {
          $from = "DATE '$($EndDate.AddDays(1 - $days[$Period]).ToString('yyyy-MM-dd'))'"
      }
      $to = "DATE '$($EndDate.ToString('yyyy-MM-dd'))'"
      $bound = ([regex]'\?').Replace($sql, $from, ($bindings - 1)).Replace('?', $to)
      $command = @"
BEGIN READ ONLY;
SET LOCAL statement_timeout = '60s';
EXPLAIN (ANALYZE, BUFFERS) $bound;
ROLLBACK;
"@
      $plan = $command | docker compose exec -T postgres sh -c 'psql -X -qAt -v ON_ERROR_STOP=1 -U $POSTGRES_USER -d thenounblog_benchmark'
      if ($LASTEXITCODE -ne 0 -or -not ($plan -match 'Execution Time:')) {
          throw 'PostgreSQL plan collection failed.'
      }
      @('', '[EXPLAIN (ANALYZE, BUFFERS)]', "Post-load replay: $Period, from=$from, to=$to") + $plan
  }

  try {
      if ($Port -eq 8080 -or $Port -lt 1 -or $Port -gt 65535) { throw 'Choose a valid P6Spy port distinct from 8080.' }
      $k6 = Get-Command k6.exe -CommandType Application -ErrorAction Stop
      foreach ($number in @($Port, 8080)) {
          if (Test-ApiPort $number) { throw "Port $number is busy. Stop the existing server before benchmarking." }
      }
      $dbEndpoint = docker compose port postgres 5432
      if ($LASTEXITCODE -ne 0 -or $dbEndpoint -notmatch '^127\.0\.0\.1:\d+$') {
          throw 'Start the local Compose postgres service first.'
      }
      $create = @'
SELECT 'CREATE DATABASE thenounblog_benchmark'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'thenounblog_benchmark')
\gexec
'@
      $create | docker compose exec -T postgres sh -c 'test x$POSTGRES_DB != xthenounblog_benchmark && psql -X -v ON_ERROR_STOP=1 -U $POSTGRES_USER -d postgres'
      if ($LASTEXITCODE -ne 0) { throw 'Cannot prepare thenounblog_benchmark.' }

      # Keep bootRun's development dependencies while owning each JVM directly.
      $work = [IO.Directory]::CreateDirectory((Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString()))).FullName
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
      # Spring applies Flyway on startup. Only seed the dedicated DB after migration.
      Start-TestApi $Port
      Write-Host 'Resetting thenounblog_benchmark and loading three years of data...'
      $seed = Get-Content -Raw -Encoding UTF8 -ErrorAction Stop -LiteralPath (Join-Path $PSScriptRoot 'seed-3-year.sql')
      $stats = $seed | docker compose exec -T postgres sh -c 'psql -X -qAt -v ON_ERROR_STOP=1 -U $POSTGRES_USER -d thenounblog_benchmark'
      if ($LASTEXITCODE -ne 0) { throw 'Benchmark seed failed. Measurement cancelled.' }
      [IO.File]::AppendAllLines($reportPath, [string[]](@('', '[thenounblog_benchmark]') + $stats), $utf8)
      Start-TestApi 8080
      Confirm-PostAggregation

      $spyLog = Join-Path $repoDir 'apps\api-user\spy.log'
      $linesBefore = @(Get-Content -LiteralPath $spyLog -ErrorAction SilentlyContinue).Count

      $response = Invoke-WebRequest -Uri "$baseUrl$Path" -UseBasicParsing -TimeoutSec 60 -ErrorAction Stop

      if (-not (Test-Path -LiteralPath $spyLog -PathType Leaf)) {
          throw "P6Spy log not found at $spyLog. Start api-user with the p6spy profile on port $Port."
      }

      $queries = @(Get-Content -LiteralPath $spyLog -ErrorAction Stop |
          Select-Object -Skip $linesBefore |
          Where-Object { $_ -match '^\d+ms \| (statement|batch) \|' })

      $sqlSection = @('', '[P6Spy]', "HTTP: $($response.StatusCode)", "SQL statements: $($queries.Count)")
      [System.IO.File]::AppendAllLines($reportPath, [string[]]($sqlSection + $queries), $utf8)

      $k6Script = Join-Path $PSScriptRoot 'recommendation.js'
      $k6BaseUrl = 'http://127.0.0.1:8080'
      [System.IO.File]::AppendAllLines($reportPath, [string[]]@('', '[k6]', "API: $k6BaseUrl$Path"), $utf8)

      $previousEncoding = [Console]::OutputEncoding
      try {
          [Console]::OutputEncoding = $utf8
          $output = & $k6.Source run --quiet --no-color --no-usage-report -e "BASE_URL=$k6BaseUrl" -e "API_PATH=$Path" $k6Script 2>&1
          $exitCode = $LASTEXITCODE
      }
      finally {
          [Console]::OutputEncoding = $previousEncoding
      }

      [System.IO.File]::AppendAllLines($reportPath, [string[]]@($output), $utf8)
      if ($exitCode -ne 0) {
          throw "k6 exited with code $exitCode."
      }
      if ($route -eq '/public/posts/popular') {
          $period = 'LAST_7_DAYS'
          if ($Path -match '[?&]period=([^&]+)') { $period = $Matches[1] }
          $range = $stats | Where-Object { $_ -like 'dataset_range|*' }
          if ($range -notmatch ' to (\d{4}-\d{2}-\d{2})$') { throw 'Missing seed date.' }
          $endDate = [datetime]::ParseExact($Matches[1], 'yyyy-MM-dd', [cultureinfo]::InvariantCulture)
          if ($endDate -ne [TimeZoneInfo]::ConvertTimeBySystemTimeZoneId([datetime]::UtcNow, 'Korea Standard Time').Date) {
              throw 'The benchmark crossed midnight in Seoul. Repeat the run.'
          }
          $plan = Get-PopularPostPlan $queries $period $endDate
          [IO.File]::AppendAllLines($reportPath, [string[]]$plan, $utf8)
      }
  }
  catch {
      [System.IO.File]::AppendAllText($reportPath, "Error: $_" + [Environment]::NewLine, $utf8)
      throw
  }
  finally {
      foreach ($server in $servers) {
          if (-not $server.HasExited) {
              Write-Host "Stopping api-user PID $($server.Id)..."
              Stop-Process -InputObject $server -ErrorAction Continue
              [void]$server.WaitForExit(10000)
          }
          $server.Dispose()
      }
      if ($work) {
          foreach ($name in @('launch.gradle', 'java.args', 'java.path', "$Port.log", "$Port.log.err", '8080.log', '8080.log.err')) {
              Remove-Item -LiteralPath (Join-Path $work $name) -ErrorAction SilentlyContinue
          }
          [IO.Directory]::Delete($work)
      }
      Write-Host "Report: $reportPath"
  }
