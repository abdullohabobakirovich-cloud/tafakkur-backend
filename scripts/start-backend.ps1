# Backend'ni mustaqil rejalashtirilgan vazifa sifatida ishga tushiradi.
# Sessiya vaqti tugashi bilan to'xtab qolmaydi; qayta yoqilganda/uyqudan chiqqanda o'z-o'zidan start oladi.
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot

# Maxfiy qiymatlar faqat mahalliy .env faylida saqlanadi (repo'ga kirmaydi)
$envFile = Join-Path $root ".env"
if (-not (Test-Path $envFile)) { throw ".env topilmadi. .env.example ni .env ga nusxalab to'ldiring." }
Get-Content $envFile | ForEach-Object {
    if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*?)\s*$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2], "Process")
    }
}

$jar = Join-Path $root "build\libs\tafakkur-backend-0.1.0.jar"
$java = "$env:TEMP\opencode\jdk17ms\jdk-17.0.21.1+2\bin\java.exe"
if (-not (Test-Path $jar)) { throw "JAR topilmadi: $jar. Avval bootJar bajaring." }
if (-not (Test-Path $java)) { throw "JDK topilmadi: $java" }

$logDir = "$env:TEMP\opencode\tafakkur-logs"
$storage = "$env:TEMP\opencode\storage"
New-Item -ItemType Directory -Force -Path $logDir, $storage | Out-Null

# Xizmat hisobi loyiha papkasini o'qishi va yozishi kerak
$svc = "tafakkur_svc"
$svcPass = $env:TFAKKUR_SVC_PASSWORD
if (-not $svcPass) { throw ".env da TFAKKUR_SVC_PASSWORD belgilanmagan" }
if (-not (& net user 2>&1 | Select-String -Pattern $svc -SimpleMatch)) {
    & net user $svc $svcPass /add | Out-Null
}
foreach ($p in @($root, "$env:TEMP\opencode", $logDir, $storage)) {
    & icacls $p /grant "${svc}:(OI)(CI)F" /T 2>&1 | Out-Null
}

# Wrapper .bat: loglarni faylga yozadi va muhit o'zgaruvchilarini belgilaydi
$bat = Join-Path $logDir "run-backend.bat"
@"
@echo off
set "STORAGE_PATH=$storage"
set "DB_URL=$env:DB_URL"
set "DB_USER=$env:DB_USER"
set "DB_PASSWORD=$env:DB_PASSWORD"
set "JWT_SECRET=$env:JWT_SECRET"
set "ADMIN_PHONE=$env:ADMIN_PHONE"
set "ADMIN_PASSWORD=$env:ADMIN_PASSWORD"
set "PAYMENT_WEBHOOK_SECRET=$env:PAYMENT_WEBHOOK_SECRET"
set "CORS_ORIGINS=$env:CORS_ORIGINS"
"$java" -jar "$jar" >> "$logDir\backend.log" 2>&1
"@ | Set-Content -Path $bat -Encoding ASCII

$task = "tafakkur-backend"
$action = New-ScheduledTaskAction -Execute $bat
$triggers = @(
    (New-ScheduledTaskTrigger -AtStartup),
    (New-ScheduledTaskTrigger -AtLogOn -User $env:USERNAME)
)
$settings = New-ScheduledTaskSettingsSet -Wake -AllowStartIfOnBatteries `
    -DontStopIfGoingOnBatteries -ExecutionTimeLimit ([TimeSpan]::Zero) `
    -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1) `
    -MultipleInstances IgnoreNew

if (Get-ScheduledTask -TaskName $task -ErrorAction SilentlyContinue) {
    Stop-ScheduledTask -TaskName $task -ErrorAction SilentlyContinue
    Unregister-ScheduledTask -TaskName $task -Confirm:$false
}
Register-ScheduledTask -TaskName $task -Action $action -Trigger $triggers `
    -Principal (New-ScheduledTaskPrincipal -UserId "$env:COMPUTERNAME\$svc" -LogonType ServiceAccount) `
    -Settings $settings -Force | Out-Null

# Eski eski JAR bilan ishlab turgan Java jarayonini to'xtatish (aks holda 8080 band bo'ladi)
Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
    ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
Start-Sleep -Seconds 2

# Hoziroq ishga tushirish (admin bo'lsak Task Scheduler "Queued" bo'lib qolishi mumkin)
$sec = ConvertTo-SecureString $svcPass -AsPlainText -Force
$cred = New-Object PSCredential("$env:COMPUTERNAME\$svc", $sec)
try {
    Start-Process -FilePath $bat -WorkingDirectory $logDir -Credential $cred -WindowStyle Hidden | Out-Null
} catch {
    Start-ScheduledTask -TaskName $task -ErrorAction SilentlyContinue
}

for ($i = 0; $i -lt 30; $i++) {
    try {
        $r = Invoke-WebRequest -Uri "http://localhost:8080/health" -UseBasicParsing -TimeoutSec 3
        Write-Host "Tayyor: HTTP $([int]$r.StatusCode) $($r.Content)"
        break
    } catch { Start-Sleep -Seconds 2 }
}
if (-not $r) { Write-Host "Server hali ko'tarilmadi. Log: $logDir\backend.log" }
