. "$PSScriptRoot\common.ps1"
$listeners = @(Get-DeploymentListeners)
$state = if (Test-Path -LiteralPath $StateFile) { Get-Content -LiteralPath $StateFile -Raw | ConvertFrom-Json }
foreach ($port in 80,8080,1433) {
    $bound = @($listeners | Where-Object LocalPort -eq $port)
    $managed = switch ($port) {
        80 { Get-ManagedProcess $state.Nginx }
        8080 { Get-ManagedProcess $state.Backend }
    }
    [pscustomobject]@{
        Port = $port
        Addresses = $bound.LocalAddress -join ', '
        ListenerPID = $bound.OwningProcess -join ', '
        ManagedPID = $managed.Id
        LoopbackOnly = Test-LoopbackOnly $bound
    }
}
