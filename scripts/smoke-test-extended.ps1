# Kengaytirilgan chekish: referal, profil, premium, admin bloklash/sovg'a, imzolangan media havolalar.
$ErrorActionPreference = "Stop"
$base = "http://localhost:8080/api/v1"
$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root ".env"
if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*?)\s*$') {
            [Environment]::SetEnvironmentVariable($matches[1], $matches[2], "Process")
        }
    }
}
$suffix = Get-Random -Minimum 10000000 -Maximum 99999999

function Call($method, $path, $body, $token) {
    $h = @{ "Content-Type" = "application/json" }
    if ($token) { $h["Authorization"] = "Bearer $token" }
    try {
        if ($body -ne $null) {
            return @{ ok = $true; data = Invoke-RestMethod -Uri "$base$path" -Method $method -Headers $h -Body ($body | ConvertTo-Json -Depth 10) }
        }
        return @{ ok = $true; data = Invoke-RestMethod -Uri "$base$path" -Method $method -Headers $h }
    } catch {
        $code = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 0 }
        return @{ ok = $false; code = $code; msg = $_.Exception.Message }
    }
}

function Must($cond, $label) {
    if (-not $cond) { throw "XATO: $label" }
    Write-Host "   OK: $label"
}

# PS 5.1 da Invoke-RestMethod -Form yo'q, shuning uchun multipart bodyni o'zimiz yig'amiz.
function Upload($id, $kind, $token) {
    $boundary = "----TafakkurBoundary$suffix"
    $head = [Text.Encoding]::ASCII.GetBytes("--$boundary`r`nContent-Disposition: form-data; name=`"file`"; filename=`"sample.pdf`"`r`nContent-Type: application/pdf`r`n`r`n")
    $content = [Text.Encoding]::ASCII.GetBytes("%PDF-1.4 smoke test")
    $tail = [Text.Encoding]::ASCII.GetBytes("`r`n--$boundary--`r`n")
    $body = [byte[]]($head + $content + $tail)
    $h = @{ "Authorization" = "Bearer $token"; "Content-Type" = "multipart/form-data; boundary=$boundary" }
    try {
        return @{ ok = $true; data = Invoke-RestMethod -Uri "$base/admin/books/$id/upload/$kind" -Method Post -Headers $h -Body $body }
    } catch {
        $code = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 0 }
        return @{ ok = $false; code = $code; msg = $_.Exception.Message }
    }
}

Write-Host "0) Admin login..."
$a = Call Post "/auth/login" @{ phone = $env:ADMIN_PHONE; password = $env:ADMIN_PASSWORD }
Must $a.ok "admin kirdi"
$admin = $a.data.accessToken

Write-Host "1) Referrer (A) ro'yxatdan o'tadi..."
$phoneA = "9$suffix"
$rA = Call Post "/auth/register" @{ phone = $phoneA; password = "Test12345"; fullName = "Referrer A" }
Must $rA.ok "A yaratildi, publicId=$($rA.data.user.publicId)"
$tokenA = $rA.data.accessToken
$codeA = $rA.data.user.referralCode
Must ($codeA.Length -ge 6) "promo kod >= 6 belgi: $codeA"

Write-Host "2) B promo kod bilan ro'yxatdan o'tadi..."
$phoneB = "8$suffix"
$rB = Call Post "/auth/register" @{ phone = $phoneB; password = "Test12345"; fullName = "User B"; promoCode = $codeA }
Must $rB.ok "B yaratildi, coins=$($rB.data.user.coins)"
$tokenB = $rB.data.accessToken

Write-Host "3) Referer mukofoti hisoblanganmi..."
$refA = Call Get "/me/referral" $null $tokenA
Must ($refA.ok -and $refA.data.count -ge 1 -and $refA.data.earnedCoins -gt 0) "A referal: count=$($refA.data.count) earned=$($refA.data.earnedCoins)"

Write-Host "4) Noto'g'ri promo kod rad etiladi..."
$bad = Call Post "/auth/register" @{ phone = "7$suffix"; password = "Test12345"; fullName = "Bad Promo"; promoCode = "XXXXXX" }
Must (-not $bad.ok -and $bad.code -eq 400) "PROMO_CODE_INVALID -> HTTP $($bad.code)"

Write-Host "5) Profil yangilanadi..."
$upd = Call Patch "/me" @{ fullName = "User B Yangi" } $tokenB
Must ($upd.ok -and $upd.data.fullName -eq "User B Yangi") "ism o'zgardi"

Write-Host "6) Parol o'zgardi va yangi parol bilan kirish..."
$pwd = Call Patch "/me/password" @{ oldPassword = "Test12345"; newPassword = "NewPass123" } $tokenB
Must $pwd.ok "parol o'zgardi"
$newLogin = Call Post "/auth/login" @{ phone = $phoneB; password = "NewPass123" }
Must $newLogin.ok "yangi parol bilan login"
$tokenB = $newLogin.data.accessToken

Write-Host "7) Premium planlari ro'yxati..."
$plans = Call Get "/premium/plans" $null $tokenB
Must ($plans.ok -and $plans.data.Count -ge 1) "planlar: $($plans.data.Count)"

Write-Host "8) Admin B ni bloklaydi..."
$block = Call Patch "/admin/users/$($rB.data.user.publicId)/block" @{ blocked = $true } $admin
Must $block.ok "bloklandi"
$blockedLogin = Call Post "/auth/login" @{ phone = $phoneB; password = "NewPass123" }
Must (-not $blockedLogin.ok -and $blockedLogin.code -eq 403) "bloklangan kirish -> HTTP $($blockedLogin.code)"
$unblock = Call Patch "/admin/users/$($rB.data.user.publicId)/block" @{ blocked = $false } $admin
Must $unblock.ok "blok ochildi"

Write-Host "9) Admin tanga va premium sovg'a qiladi..."
$gift = Call Post "/admin/users/$($rB.data.user.publicId)/coins-gift" @{ amount = 100; reason = "Test sovga" } $admin
Must $gift.ok "100 tanga berildi"
$prem = Call Post "/admin/users/$($rB.data.user.publicId)/premium-gift" @{ days = 7 } $admin
Must $prem.ok "7 kun premium berildi"
$mine = Call Get "/premium/me" $null $tokenB
Must ($mine.ok -and $mine.data.active -eq $true) "premium faol: $($mine.data.expiresAt)"

Write-Host "10) Media fayl imzolari..."
$book = Call Post "/admin/books" @{ title = "Media test"; author = "A"; pdfKey = "books/test.pdf"; audioKey = "books/test.mp3"; filmKey = "books/test.mp4"; premiumOnly = $true } $admin
Must $book.ok "kitob yaratildi: $($book.data.id)"
$media = Call Get "/books/$($book.data.id)/read" $null $tokenB
Must ($media.ok -and $media.data.pdf -like "*sig=*") "pdf imzolangan URL olindi"
Must ($media.data.audio -like "*sig=*" -and $media.data.film -like "*sig=*") "audio va film URL olindi"

Write-Host "11) Premiumsiz foydalanuvchi media ololmaydi..."
$denied = Call Get "/books/$($book.data.id)/read" $null $tokenA
Must (-not $denied.ok -and $denied.code -eq 403) "premium talab -> HTTP $($denied.code)"

Write-Host "12) Imzolangan URL orqali fayl olinadi..."
$dir = "$env:TEMP\opencode\storage\books"
New-Item -ItemType Directory -Force -Path $dir | Out-Null
"TAFAKKUR TEST PDF" | Set-Content -Path (Join-Path $dir "test.pdf") -Encoding ASCII
$pdfUrl = if ($media.data.pdf -like "http*") { $media.data.pdf } else { "http://localhost:8080$($media.data.pdf)" }
try {
    $file = Invoke-WebRequest -Uri $pdfUrl -UseBasicParsing -TimeoutSec 10
    # PowerShell 5.1 binar kontentni Byte[] qaytaradi -> matn bilan solishtirib bo'lmaydi
    Must ($file.Content.Length -gt 0 -and $file.Headers['Content-Type'] -like "application/pdf*") `
        "PDF olindi: HTTP $([int]$file.StatusCode), $($file.Content.Length) bayt"
} catch {
    Must $false "PDF olinmadi: $($_.Exception.Message)"
}

Write-Host "13) Kunlik bonus..."
$bonusBefore = Call Get "/me" $null $tokenA
$bonus = Call Post "/me/daily-bonus" $null $tokenA
Must ($bonus.ok -and $bonus.data.amount -gt 0) "kunlik bonus: $($bonus.data.amount) tanga, $($bonus.data.streak)-kun"
$bonusAgain = Call Post "/me/daily-bonus" $null $tokenA
Must (-not $bonusAgain.ok -and $bonusAgain.code -eq 409) "ikkinchi bonus rad etildi -> HTTP $($bonusAgain.code)"
$bonusStatus = Call Get "/me/daily-bonus" $null $tokenA
Must ($bonusStatus.ok -and $bonusStatus.data.claimedToday -eq $true) "bugunlik bonus holati:true"
Must ($bonus.data.balance -gt $bonusBefore.data.coins) "tanga balansi oshdi: $($bonus.data.balance)"

Write-Host "14) Muallif bo'yicha kitoblar..."
$authorName = "Muallif Test $suffix"
$freeBook = Call Post "/admin/books" @{ title = "Xatcho'p va test"; author = $authorName; isPaid = $false } $admin
Must $freeBook.ok "tekin kitob yaratildi: $($freeBook.data.id)"
$authorPage = Call Get "/books/by-author?author=$([uri]::EscapeDataString($authorName))" $null $null
$foundAuthor = @($authorPage.data.content | Where-Object { $_.id -eq $freeBook.data.id })
Must ($authorPage.ok -and $foundAuthor.Count -eq 1) "muallif kitobi topildi"

Write-Host "15) Xatcho'p (matn + audio)..."
$bmText = Call Put "/books/$($freeBook.data.id)/bookmarks" @{ kind = "TEXT"; position = 123; page = 7; note = "Bu yerda to'xtadim" } $tokenA
$bmAudio = Call Put "/books/$($freeBook.data.id)/bookmarks" @{ kind = "AUDIO"; position = 45 } $tokenA
Must ($bmText.ok -and $bmAudio.ok) "matn va audio xatcho'plari saqlandi"
$bmList = Call Get "/books/$($freeBook.data.id)/bookmarks" $null $tokenA
Must (@($bmList.data).Count -eq 2) "ikki xatcho'p bor"
$bmDelete = Call Delete "/books/$($freeBook.data.id)/bookmarks/AUDIO" $null $tokenA
Must $bmDelete.ok "audio xatcho'p o'chirildi"
$bmList2 = Call Get "/books/$($freeBook.data.id)/bookmarks" $null $tokenA
Must (@($bmList2.data).Count -eq 1) "bitta xatcho'p qoldi"

Write-Host "16) Fikr va baho..."
$review = Call Post "/books/$($freeBook.data.id)/reviews" @{ rating = 5; comment = "Ajoyib kitob" } $tokenA
Must ($review.ok -and $review.data.rating -eq 5) "baho qo'yildi: 5"
$bookDetail = Call Get "/books/$($freeBook.data.id)" $null $null
Must ($bookDetail.data.ratingAvg -eq 5 -and $bookDetail.data.ratingCount -eq 1) "reyting yangilandi: $($bookDetail.data.ratingAvg)"
$reviewUpd = Call Post "/books/$($freeBook.data.id)/reviews" @{ rating = 4; comment = "Yaxshi" } $tokenA
$bookDetail2 = Call Get "/books/$($freeBook.data.id)" $null $null
Must ($reviewUpd.ok -and $bookDetail2.data.ratingAvg -eq 4) "baho tahrirlandi: $($bookDetail2.data.ratingAvg)"

Write-Host "17) Kitob testi va sertifikat..."
$quizSave = Call Put "/admin/books/$($freeBook.data.id)/quiz" @{
    title = "Kitob bo'yicha test"
    passingScore = 100
    isActive = $true
    questions = @(
        @{ prompt = "1 + 1 = ?"; options = @("1", "2", "3"); correctIndex = 1 },
        @{ prompt = "O'zbekiston poytaxti?"; options = @("Toshkent", "Samarqand"); correctIndex = 0 }
    )
} $admin
Must $quizSave.ok "admin testni qo'shdi"
$quizLocked = Call Get "/books/$($freeBook.data.id)/quiz" $null $tokenA
Must (-not $quizLocked.ok -and $quizLocked.code -eq 403) "tugatmagan foydalanuvchiga test yopiq -> HTTP $($quizLocked.code)"
$completed = Call Post "/books/$($freeBook.data.id)/complete" $null $tokenA
Must $completed.ok "kitob tugatildi deb belgilandi"
$quiz = Call Get "/books/$($freeBook.data.id)/quiz" $null $tokenA
Must ($quiz.ok -and @($quiz.data.questions).Count -eq 2) "test savollari olindi"
$wrong = Call Post "/books/$($freeBook.data.id)/quiz/attempt" @{ answers = @(0, 1) } $tokenA
Must ($wrong.ok -and $wrong.data.passed -eq $false -and $wrong.data.certificate -eq $null) "noto'g'ri javob: sertifikat yo'q"
$right = Call Post "/books/$($freeBook.data.id)/quiz/attempt" @{ answers = @(1, 0) } $tokenA
Must ($right.ok -and $right.data.passed -eq $true -and $right.data.score -eq 100) "100% natija"
$cert = $right.data.certificate
Must ($cert.certificateNo -like "TAF-*") "sertifikat raqami: $($cert.certificateNo)"
$certs = Call Get "/me/certificates" $null $tokenA
Must (@($certs.data).Count -ge 1) "sertifikatlar ro'yxatida bor"
$certUrl = if ($cert.downloadUrl -like "http*") { $cert.downloadUrl } else { "http://localhost:8080$($cert.downloadUrl)" }
try {
    $certFile = Invoke-WebRequest -Uri $certUrl -UseBasicParsing -TimeoutSec 10
    $pdfHeader = [System.Text.Encoding]::ASCII.GetString([byte[]]$certFile.Content[0..3])
    Must ($pdfHeader -eq "%PDF") "PDF sertifikat olindi: HTTP $([int]$certFile.StatusCode), $($certFile.Content.Length) bayt"
} catch {
    Must $false "PDF sertifikat olinmadi: $($_.Exception.Message)"
}

Write-Host "18) Yangi kitob bildirishnomasi..."
$noticeBook = Call Post "/admin/books" @{ title = "Xabar kitobi $suffix"; author = "Xabar muallifi $suffix"; isPaid = $false } $admin
Must ($noticeBook.ok -and $noticeBook.data.notifications -gt 0) "yangi kitob uchun $($noticeBook.data.notifications) ta xabar yaratildi"
$notifs = Call Get "/notifications?page=0&size=100" $null $tokenA
$mine = @($notifs.data.content | Where-Object { $_.bookId -eq $noticeBook.data.id -and $_.type -eq "NEW_BOOK" })
Must ($notifs.ok -and $mine.Count -eq 1) "A ning xabarlari ichida yangi kitob bor"
$readOne = Call Post "/notifications/$($mine[0].id)/read" $null $tokenA
Must $readOne.ok "xabar o'qilgan deb belgilandi"

Write-Host "19) Xabar sozlamasi va o'qilganlar..."
$off = Call Patch "/notifications/settings" @{ newBookNotifications = $false } $tokenA
Must ($off.ok -and $off.data.newBookNotifications -eq $false) "xabarlar o'chirildi"
$bookNoNotice = Call Post "/admin/books" @{ title = "Xabarsiz kitob $suffix"; author = "Xabar muallifi $suffix"; isPaid = $false } $admin
$notifs2 = Call Get "/notifications?page=0&size=100" $null $tokenA
$got = @($notifs2.data.content | Where-Object { $_.bookId -eq $bookNoNotice.data.id })
Must ($bookNoNotice.ok -and $got.Count -eq 0) "o'chirgan foydalanuvchiga yangi xabar kelmadi"
$readAll = Call Post "/notifications/read-all" $null $tokenA
$unread = Call Get "/notifications/unread-count" $null $tokenA
Must ($readAll.ok -and $unread.data.unreadCount -eq 0) "barcha xabarlar o'qildi: unread=0"
$delNotif = Call Delete "/notifications/$($mine[0].id)" $null $tokenA
Must $delNotif.ok "xabar o'chirildi"
$on = Call Patch "/notifications/settings" @{ newBookNotifications = $true } $tokenA
Must $on.ok "xabarlar qayta yoqildi"

Write-Host "20) Kitob turlari (bosh sahifa)..."
$types = Call Get "/books/types" $null $null
Must ($types.ok -and $types.data -contains "DARSLIK" -and $types.data -contains "ADABIY" -and $types.data -contains "QOSHIMCHA") "turlar: $($types.data -join ', ')"
$typeBook = Call Post "/admin/books" @{
    title = "Darslik $suffix"; author = "Darslik muallifi $suffix"
    bookType = "DARSLIK"; isPaid = $false; filmUrl = "https://t.me/tafakkur_sample/123"
} $admin
$byType = Call Get "/books/by-type?type=DARSLIK&size=100" $null $null
$foundType = @($byType.data.content | Where-Object { $_.id -eq $typeBook.data.id })
Must ($typeBook.ok -and $byType.ok -and $foundType.Count -eq 1) "darslik turi bo'yicha topildi"
$typeDetail = Call Get "/books/$($typeBook.data.id)" $null $null
Must ($typeDetail.data.bookType -eq "DARSLIK" -and $typeDetail.data.filmUrl -like "https://t.me/*") "film havolasi saqlandi"

Write-Host "21) Admin fayl yuklash..."
$up = Upload $typeBook.data.id "pdf" $admin
Must ($up.ok -and $up.data.key -like "pdf_*") "PDF yuklandi: $($up.data.key)"
$upAudio = Upload $typeBook.data.id "audio" $admin
Must ($upAudio.ok -and $upAudio.data.key -like "audio_*") "audio yuklandi"
$media = Call Get "/books/$($typeBook.data.id)/read" $null $tokenA
Must ($media.ok -and $media.data.pdf -like "*exp=*" -and $media.data.filmUrl -like "https://t.me/*") "imzolangan PDF havolasi + filmUrl olindi"

Write-Host "22) Kunlik bonus: 2 kun kirmasa 1-kunga qaytadi..."
$resetSql = "UPDATE users SET last_bonus_date = current_date - 3, bonus_streak = 5 WHERE public_id = $($rA.data.user.publicId);"
& py "$root\scripts\pg-query.py" $resetSql | Out-Null
$reset = Call Post "/me/daily-bonus" $null $tokenA
Must ($reset.ok -and $reset.data.streak -eq 1) "2 kun o'tkazib yuborilganda streak=1 (olindi: $($reset.data.streak))"

Write-Host "TUGADI: kengaytirilgan oqimlar ham ishladi."
