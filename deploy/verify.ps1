# Run against the actual port 80 deployment. No successful writes are requested.
. "$PSScriptRoot\common.ps1"
Add-Type -AssemblyName System.Net.Http
$handler = [System.Net.Http.HttpClientHandler]::new()
$handler.UseProxy = $false
$handler.AllowAutoRedirect = $false
$client = [System.Net.Http.HttpClient]::new($handler)
$client.BaseAddress = [Uri]'http://127.0.0.1/'
$client.Timeout = [TimeSpan]::FromSeconds(15)

function Test-HiyoriEndpoint([string]$Path, [int]$Expected, [string]$Body) {
    if ($Body) {
        $content = [System.Net.Http.StringContent]::new($Body, [Text.Encoding]::UTF8, 'application/json')
        $response = $client.PostAsync($Path, $content).GetAwaiter().GetResult()
    } else {
        $response = $client.GetAsync($Path).GetAwaiter().GetResult()
    }
    try {
        if ([int]$response.StatusCode -ne $Expected) {
            throw "Unexpected response for $Path ($([int]$response.StatusCode), expected $Expected)"
        }
        if (!$response.Headers.Contains('Content-Security-Policy')) { throw "Missing CSP on $Path" }
        return [pscustomobject]@{
            Text = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
            Type = $response.Content.Headers.ContentType.MediaType
            Cache = [string]$response.Headers.CacheControl
        }
    } finally {
        $response.Dispose()
        if ($content) { $content.Dispose() }
    }
}

try {
    $index = [IO.File]::ReadAllText((Join-Path $Project 'frontend\dist\index.html'))
    foreach ($path in '/', '/index.html', '/login', '/register') {
        $page = Test-HiyoriEndpoint $path 200
        if ($page.Text -cne $index -or $page.Cache -notmatch 'no-store') { throw "Wrong SPA or cache at $path" }
    }
    $asset = [regex]::Match($index, '/assets/[^"]+[.]js"').Value.TrimEnd('"')
    if (!$asset) { throw 'No production JS asset found.' }
    $scriptFile = Test-HiyoriEndpoint $asset 200
    if ($scriptFile.Type -ne 'application/javascript' -or $scriptFile.Cache -notmatch 'immutable') {
        throw 'Unexpected production asset type or cache policy.'
    }
    foreach ($path in '/.env','/.git/config','/nginx.conf','/application.yml','/assets/missing.js') {
        $null = Test-HiyoriEndpoint $path 404
    }
    Write-Host 'PASS: production SPA, direct routes, caching, security headers and file restrictions'
    $posts = (Test-HiyoriEndpoint '/api/posts' 200).Text | ConvertFrom-Json
    if ($posts.code -ne 'OK') { throw 'Posts endpoint failed.' }
    if (!$posts.data.Count) { throw 'No post available to verify comments.' }
    $postId = [long]$posts.data[0].postId
    foreach ($path in "/api/posts/$postId", "/api/posts/$postId/comments") {
        $result = (Test-HiyoriEndpoint $path 200).Text | ConvertFrom-Json
        if ($result.code -ne 'OK') { throw "Invalid response for $path" }
    }
    # Empty JSON cannot create a post. Security rejects it before validation for anonymous users.
    $null = Test-HiyoriEndpoint '/api/posts' 401 '{}'
    Write-Host 'PASS: public posts, comments and anonymous rejection'
    if (!$env:VERIFY_PHONE -or !$env:VERIFY_PASSWORD) { throw 'Login check requires VERIFY_PHONE and VERIFY_PASSWORD.' }
    $payload = @{ phoneNumber = $env:VERIFY_PHONE; password = $env:VERIFY_PASSWORD } | ConvertTo-Json -Compress
    $login = (Test-HiyoriEndpoint '/api/auth/login' 200 $payload).Text | ConvertFrom-Json
    if (!$login.data.accessToken) { throw 'Missing access token.' }
    $client.DefaultRequestHeaders.Authorization = [System.Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer', $login.data.accessToken)
    $null = Test-HiyoriEndpoint '/api/posts' 400 '{}'
    Write-Host 'PASS: login and Bearer forwarding, invalid request rejected without creating a post'
} finally {
    $client.Dispose()
    $payload = $null
    $login = $null
}
