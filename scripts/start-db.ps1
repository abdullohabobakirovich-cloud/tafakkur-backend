# Portativ PostgreSQL 16 ni ishga tushiradi (Docker kerak emas).
# Binaries: zonky embedded-postgres-binaries-windows-amd64 16.4.0 ichidagi .txz.
# PostgreSQL administrator huquqi bilan ishlamagani uchun NETWORK SERVICE hisobidan ishga tushiriladi.
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root ".env"
if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*?)\s*$') {
            [Environment]::SetEnvironmentVariable($matches[1], $matches[2], "Process")
        }
    }
}

$binDir = Get-ChildItem "$env:TEMP\opencode\pg16" -Recurse -Filter "initdb.exe" |
    Select-Object -First 1 -ExpandProperty DirectoryName
if (-not $binDir) { throw "PostgreSQL binariy topilmadi. Avval 16.4.0 paketini yuklab chiqaring." }

$dataDir = "$env:TEMP\opencode\pgdata"

if (-not (Test-Path (Join-Path $dataDir "PG_VERSION"))) {
    Write-Host "Bazani boshlang'ichlash..."
    & (Join-Path $binDir "initdb.exe") -D $dataDir -U tafakkur -A trust --encoding=UTF8 --locale=C | Out-Null
}

# NETWORK SERVICE papkaga yozishi kerak
foreach ($p in @("$env:TEMP\opencode", "$env:TEMP\opencode\pg16", $dataDir)) {
    & icacls $p /grant "NETWORK SERVICE:(OI)(CI)F" /T 2>&1 | Out-Null
}

$task = "tafakkur-postgres"
$pgExe = Join-Path $binDir "postgres.exe"
$pgArgs = "-D `"$dataDir`" -p 5432 -h 127.0.0.1"
$action = New-ScheduledTaskAction -Execute $pgExe -Argument $pgArgs
# Tizim qayta ishga tushganda va foydalanuvchi kirganda avtomatik start.
# Wake: uyqu rejimidan uyg'otib ishga tushirish imkoniyati (power sozlamasi ruxsat bersa).
# ExecutionTimeLimit=0: PostgreSQL 3 kundan keyin o'chib qolmasligi uchun.
$settings = New-ScheduledTaskSettingsSet -Wake -AllowStartIfOnBatteries `
    -DontStopIfGoingOnBatteries -ExecutionTimeLimit ([TimeSpan]::Zero) `
    -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1) `
    -MultipleInstances IgnoreNew
$triggers = @(
    (New-ScheduledTaskTrigger -AtStartup),
    (New-ScheduledTaskTrigger -AtLogOn -User $env:USERNAME)
)

# Eski vazifa "Queued" holatda qolib ketishi mumkin — yangisini yaratamiz.
if (Get-ScheduledTask -TaskName $task -ErrorAction SilentlyContinue) {
    Stop-ScheduledTask -TaskName $task -ErrorAction SilentlyContinue
    Unregister-ScheduledTask -TaskName $task -Confirm:$false
}
Register-ScheduledTask -TaskName $task -Action $action -Trigger $triggers `
    -Principal (New-ScheduledTaskPrincipal -UserId "NETWORK SERVICE" -LogonType ServiceAccount) `
    -Settings $settings -Force | Out-Null

# Agar admin sifatida ishga tushirilgan bo'lsa, Task Scheduler "Queued" bo'lib qolishi mumkin.
# Shu sababli postgresni bevosita unprivileged hisobdan ham ishga tushiramiz.
$isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
if ($isAdmin) {
    $svcUser = "tafakkur_svc"
    $svcPass = $env:TFAKKUR_SVC_PASSWORD
    if (-not $svcPass) { throw ".env da TFAKKUR_SVC_PASSWORD belgilanmagan" }
    if (-not (& net user 2>&1 | Select-String -Pattern $svcUser -SimpleMatch)) {
        & net user $svcUser $svcPass /add | Out-Null
    }
    foreach ($p in @("$env:TEMP\opencode", "$env:TEMP\opencode\pg16", $dataDir)) {
        & icacls $p /grant "${svcUser}:(OI)(CI)F" /T 2>&1 | Out-Null
    }
    $sec = ConvertTo-SecureString $svcPass -AsPlainText -Force
    $cred = New-Object PSCredential("$env:COMPUTERNAME\$svcUser", $sec)
    # eski pid fayl noto'g'ri qolgan bo'lishi mumkin
    Remove-Item (Join-Path $dataDir "postmaster.pid") -Force -ErrorAction SilentlyContinue
    try {
        Start-Process -FilePath $pgExe -ArgumentList @("-D", $dataDir, "-p", "5432", "-h", "127.0.0.1") `
            -WorkingDirectory $binDir -Credential $cred -WindowStyle Hidden | Out-Null
    } catch {
        # fallback: scheduled task
        Start-ScheduledTask -TaskName $task -ErrorAction SilentlyContinue
    }
} else {
    # oddiy foydalanuvchi sifatida ishga tushsa — to'g'ridan-to'g'ri start
    Remove-Item (Join-Path $dataDir "postmaster.pid") -Force -ErrorAction SilentlyContinue
    Start-Process -FilePath $pgExe -ArgumentList @("-D", $dataDir, "-p", "5432", "-h", "127.0.0.1") `
        -WorkingDirectory $binDir -WindowStyle Hidden | Out-Null
}
Start-Sleep -Seconds 6

$listen = Get-NetTCPConnection -LocalPort 5432 -State Listen -ErrorAction SilentlyContinue
if (-not $listen) { throw "PostgreSQL 5432 da ishga tushmadi" }

py (Join-Path $PSScriptRoot "create-db.py")
Write-Host "Tayyor: postgresql://tafakkur@localhost:5432/tafakkur"
