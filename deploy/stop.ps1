. "$PSScriptRoot\common.ps1"
if (!(Test-Path -LiteralPath $StateFile)) { Write-Host 'No managed deployment.'; return }
$state = Get-Content -LiteralPath $StateFile -Raw | ConvertFrom-Json
$proxy = Get-ManagedProcess $state.Nginx
$backend = Get-ManagedProcess $state.Backend
if ($proxy) {
    $masterId = Get-Content -LiteralPath (Join-Path $RunDir 'nginx.pid') -First 1
    if ([int]$masterId -ne $proxy.Id) { throw 'Unexpected nginx master PID. Stop aborted.' }
    Push-Location $Project
    try {
        & $proxy.Path @NginxArgs -s quit
        if ($LASTEXITCODE -or !$proxy.WaitForExit(15000)) { throw 'Nginx did not stop. Retry after connections drain.' }
    } finally { Pop-Location }
}
if ($backend) {
    Stop-Process -InputObject $backend -ErrorAction Stop
    if (!$backend.WaitForExit(10000)) { throw 'Backend did not exit.' }
}
Remove-Item -LiteralPath $StateFile
Write-Host 'Managed deployment stopped. SQL Server was not changed.'
