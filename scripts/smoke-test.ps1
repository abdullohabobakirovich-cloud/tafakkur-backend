# Tafakkur backend — oddiy chekish skripti.
# Ishlatish: server ishga tushgandan keyin  ->  powershell -File scripts\smoke-test.ps1
$ErrorActionPreference = "Stop"
$base = "http://localhost:8080/api/v1"
$envFile = Join-Path (Split-Path -Parent $PSScriptRoot) ".env"
if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*?)\s*$') {
            [Environment]::SetEnvironmentVariable($matches[1], $matches[2], "Process")
        }
    }
}
$phone = "9" + (Get-Random -Minimum 10000000 -Maximum 99999999)
$pass = "Test12345"

function Post($path, $body, $token) {
    $h = @{ "Content-Type" = "application/json" }
    if ($token) { $h["Authorization"] = "Bearer $token" }
    return Invoke-RestMethod -Uri "$base$path" -Method Post -Headers $h -Body ($body | ConvertTo-Json -Depth 10)
}
function Get_($path, $token) {
    $h = @{}
    if ($token) { $h["Authorization"] = "Bearer $token" }
    return Invoke-RestMethod -Uri "$base$path" -Method Get -Headers $h
}

Write-Host "1) Royxatdan otish..."
$r = Post "/auth/register" @{ phone = $phone; password = $pass; fullName = "Test User" }
$userToken = $r.accessToken
Write-Host "   publicId=$($r.user.publicId)  referralCode=$($r.user.referralCode)  coins=$($r.user.coins)"

Write-Host "2) Login..."
$l = Post "/auth/login" @{ phone = $phone; password = $pass }
Write-Host "   OK, accessToken olishdi"

Write-Host "3) Admin login..."
$a = Post "/auth/login" @{ phone = $env:ADMIN_PHONE; password = $env:ADMIN_PASSWORD }
$adminToken = $a.accessToken
Write-Host "   role=$($a.user.role)  publicId=$($a.user.publicId)"

Write-Host "4) Kitob yaratish..."
$b = Post "/admin/books" @{ title = "Test kitob"; author = "Test muallif"; isPaid = $true; priceCoins = 10 } $adminToken
Write-Host "   id=$($b.id)"

Write-Host "5) Katalog va qidiruv..."
$c = Get_ "/books?q=Test" $userToken
Write-Host "   topildi=$($c.content.Count)"
$t = Get_ "/search/trending" $userToken
Write-Host "   trending=$($t.Count)"

Write-Host "6) Kitob sotib olish..."
$p = Post "/books/$($b.id)/purchase" @{} $userToken
Write-Host "   OK"

Write-Host "7) Referal va statistika..."
$ref = Get_ "/me/referral" $userToken
Write-Host "   code=$($ref.code)  count=$($ref.count)"
$st = Get_ "/admin/stats" $adminToken
Write-Host "   users=$($st.users)  books=$($st.books)  referrals=$($st.referrals)"

Write-Host "TUGADI: barcha asosiy oqimlar ishladi."
