param([switch]$CheckOnly)
. "$PSScriptRoot\common.ps1"

$nginx = Resolve-NginxExe
if (!(Test-Path -LiteralPath (Join-Path $Project 'frontend\dist\index.html'))) { throw 'Run build.ps1 first.' }
New-Item -ItemType Directory -Path $RunDir -Force | Out-Null
Push-Location $Project
try {
    & $nginx @NginxArgs -t
    if ($LASTEXITCODE) { throw 'nginx -t failed.' }
    if ($CheckOnly) { return }
    if (Test-Path -LiteralPath $StateFile) { throw 'Deployment state exists. Check status.ps1 and stop.ps1 first.' }

    $listeners = @(Get-DeploymentListeners)
    $sql = @($listeners | Where-Object LocalPort -eq 1433)
    if (!(Test-LoopbackOnly $sql)) {
        throw "Expected SQL Server 127.0.0.1:1433 (optional [::1]:1433). Actual: $(Format-DeploymentListeners $sql)."
    }
    $occupied = @($listeners | Where-Object { $_.LocalPort -in 80,8080 })
    if ($occupied.Count) {
        throw "Expected ports 80 and 8080 to be free. Actual: $(Format-DeploymentListeners $occupied)."
    }
    foreach ($name in 'DB_USERNAME','DB_PASSWORD','JWT_SECRET') {
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name))) {
            throw "Missing environment variable: $name"
        }
    }
    if ($env:DB_NAME -and $env:DB_NAME -cne 'SocialMedia') { throw 'Expected DB_NAME=SocialMedia.' }
    if (Get-ChildItem Env: | Where-Object { $_.Name -match '^SPRING_(DATASOURCE_|APPLICATION_JSON|CONFIG_)' }) {
        throw 'Remove external Spring datasource/config overrides for this deployment.'
    }
    $jars = @(Get-ChildItem -LiteralPath backend\target -File -Filter 'backend-*.jar')
    if ($jars.Count -ne 1) { throw 'Expected one backend JAR. Run build.ps1.' }
    $java = Resolve-DeploymentJava
    $javaArgs = @('-jar', ('"backend/target/' + $jars[0].Name + '"'),
        '--spring.profiles.active=local', '--server.address=127.0.0.1', '--server.port=8080',
        '--server.forward-headers-strategy=none', '--DB_NAME=SocialMedia',
        '--spring.datasource.url=jdbc:sqlserver://127.0.0.1:1433;databaseName=SocialMedia;encrypt=true;trustServerCertificate=true')
    $state = @{}
    try {
        $app = Start-Process -FilePath $java -ArgumentList $javaArgs -WorkingDirectory $Project -WindowStyle Hidden -PassThru -RedirectStandardOutput "$RunDir\backend.log" -RedirectStandardError "$RunDir\backend-error.log"
        $state.Backend = Get-ProcessIdentity $app $java
        Save-DeploymentState $state
        Write-Host "Starting Tomcat: $java PID=$($app.Id), expected 127.0.0.1:8080"
        try {
            Wait-DeploymentHttp $app 'http://127.0.0.1:8080/api/posts'
        } catch {
            $actual = @(Get-DeploymentListeners | Where-Object LocalPort -eq 8080)
            throw "$($_.Exception.Message) Expected Tomcat 127.0.0.1:8080 PID=$($app.Id). Actual: $(Format-DeploymentListeners $actual)."
        }
        $tomcat = @(Get-DeploymentListeners | Where-Object LocalPort -eq 8080)
        Assert-TomcatListeners $tomcat $app
        Write-Host "Tomcat ready: $(Format-DeploymentListeners $tomcat)"

        # Do not pass application secrets to the long-lived reverse proxy process.
        $saved = @{}
        try {
            foreach ($key in 'DB_USERNAME','DB_PASSWORD','JWT_SECRET') {
                $saved[$key] = [Environment]::GetEnvironmentVariable($key)
                [Environment]::SetEnvironmentVariable($key, $null, 'Process')
            }
            $proxy = Start-Process -FilePath $nginx -ArgumentList $NginxArgs -WorkingDirectory $Project -WindowStyle Hidden -PassThru
        } finally {
            foreach ($key in $saved.Keys) { [Environment]::SetEnvironmentVariable($key, $saved[$key], 'Process') }
        }
        $state.Nginx = Get-ProcessIdentity $proxy $nginx
        Save-DeploymentState $state
        Wait-DeploymentHttp $proxy 'http://127.0.0.1/api/posts'
        Write-Host 'Hiyori is ready at http://127.0.0.1/'
    } catch {
        & "$PSScriptRoot\stop.ps1"
        throw
    }
} finally { Pop-Location }
