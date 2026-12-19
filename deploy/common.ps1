$ErrorActionPreference = 'Stop'
$Project = Split-Path -Parent $PSScriptRoot
$RunDir = Join-Path $PSScriptRoot 'run'
$StateFile = Join-Path $RunDir 'processes.json'
$NginxArgs = @('-p', './', '-c', 'deploy/nginx/nginx.conf', '-e', 'stderr')

function Resolve-NginxExe {
    if ($env:NGINX_HOME) {
        return (Get-Item -LiteralPath (Join-Path $env:NGINX_HOME 'nginx.exe')).FullName
    }
    $exe = Get-Command nginx.exe -CommandType Application -ErrorAction SilentlyContinue
    if (!$exe) { throw 'Set NGINX_HOME to the directory containing nginx.exe.' }
    return $exe.Source
}

function Resolve-DeploymentJava {
    # Oracle javapath can spawn a child JVM. Manage the actual JDK executable.
    if ([string]::IsNullOrWhiteSpace($env:JAVA_HOME) -or
        !(Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'release') -PathType Leaf)) {
        throw 'Set JAVA_HOME to the JDK directory containing release and bin\java.exe.'
    }
    return (Get-Item -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe')).FullName
}

function Get-DeploymentListeners {
    Get-NetTCPConnection -State Listen | Where-Object { $_.LocalPort -in 80,8080,1433 }
}

function Format-DeploymentListeners($Listeners) {
    $rows = @($Listeners | ForEach-Object {
        $address = $_.LocalAddress
        if ($address -like '*:*') { $address = "[$address]" }
        '{0}:{1} PID={2}' -f $address, $_.LocalPort, $_.OwningProcess
    })
    if (!$rows.Count) { return '<none>' }
    return $rows -join ', '
}

function Assert-TomcatListeners($Listeners, $App) {
    $bound = @($Listeners | Where-Object LocalPort -eq 8080)
    $foreign = @($bound | Where-Object { $_.OwningProcess -ne $App.Id })
    if ($App.HasExited -or !(Test-LoopbackOnly $bound) -or $foreign.Count -gt 0) {
        $actual = Format-DeploymentListeners $bound
        throw "Expected Tomcat 127.0.0.1:8080 (optional [::1]:8080), all owned by PID=$($App.Id), exited=$($App.HasExited). Actual: $actual."
    }
}

function Test-LoopbackOnly($Listeners) {
    $addresses = @($Listeners | ForEach-Object { $_.LocalAddress })
    return ($addresses.Count -gt 0 -and $addresses -contains '127.0.0.1' -and
        @($addresses | Where-Object { $_ -notin '127.0.0.1','::1' }).Count -eq 0)
}

function Get-ProcessIdentity($Process, [string]$ExecutablePath) {
    # Start-Process can return before Process.Path is available. Pin the resolved launch path.
    if ([string]::IsNullOrWhiteSpace($ExecutablePath)) { throw 'Missing executable path.' }
    return @{ Id = $Process.Id; Started = $Process.StartTime.ToFileTimeUtc().ToString(); Path = $ExecutablePath }
}

function Get-ManagedProcess($Identity) {
    if (!$Identity) { return }
    $current = Get-Process -Id $Identity.Id -ErrorAction SilentlyContinue
    if (!$current) { return }
    $started = $current.StartTime.ToFileTimeUtc().ToString()
    $path = $current.Path
    if ([string]::IsNullOrWhiteSpace($Identity.Path) -or $started -ne $Identity.Started -or $path -ne $Identity.Path) {
        throw "Process identity mismatch for PID=$($Identity.Id). Expected Started=$($Identity.Started) Path='$($Identity.Path)'; actual Started=$started Path='$path'. Refusing process control."
    }
    return $current
}

function Save-DeploymentState($State) {
    $State | ConvertTo-Json | Set-Content -LiteralPath $StateFile -Encoding UTF8
}

function Wait-DeploymentHttp($Process, $Url) {
    for ($i = 0; $i -lt 40; $i++) {
        if ($Process.HasExited) { throw 'Service exited. Check deploy/run logs.' }
        try {
            $result = Invoke-RestMethod -Uri $Url -TimeoutSec 2
            if ($result.code -eq 'OK') { return }
        } catch {
            if ($_.Exception.Response) { throw "API failed at $Url. Check deployment logs." }
        }
        Start-Sleep -Milliseconds 750
    }
    throw "API readiness timed out at $Url."
}
