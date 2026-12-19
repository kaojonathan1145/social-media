. "$PSScriptRoot\common.ps1"
if (Test-Path -LiteralPath $StateFile) { throw 'Stop the managed deployment before rebuilding.' }
Push-Location (Join-Path $Project 'frontend')
try {
    & npm.cmd ci
    if ($LASTEXITCODE) { throw 'npm ci failed.' }
    & npm.cmd run build
    if ($LASTEXITCODE) { throw 'Vue build failed.' }
} finally { Pop-Location }

Push-Location (Join-Path $Project 'backend')
try {
    & .\mvnw.cmd -B -ntp clean package
    if ($LASTEXITCODE) { throw 'Maven package failed.' }
} finally { Pop-Location }
