# Tafakkur — Backend

Ta'lim ilovasi **Tafakkur** uchun faqat backend (API + ma'lumotlar bazasi). Frontend/mobile qismi bu loyihaga kirmaydi.

## Texnologiya

- **Kotlin** + **Spring Boot 3.5** (Ktor emas: admin/statistika/JWT uchun tayyor modullar ko'p)
- **PostgreSQL 16+** (to'liq matnli qidiruv, `pg_trgm`, JSONB)
- **JWT** (access + refresh), **BCrypt** parollar
- **Flyway** migratsiyalar
- **Mahalliy disk / MinIO** — PDF/audio/video fayllar uchun
- **Gradle Kotlin DSL** (`build.gradle.kts`), Java 17+

## Asosiy modullar

| Modul | Vazifa |
|---|---|
| `auth` | Ro'yxatdan o'tish, login, refresh, promo kodni qo'llash |
| `user` | Profil, rasm, ism/parol, ID, bloklash |
| `catalog` | 6000+ kitob, muallif, janr, teglar, PDF/audio/film/multfilm |
| `search` | To'liq matnli qidiruv, eng ko'p qidirilganlar, tavsiyalar |
| `referral` | Promo kod, referal tangalari, TOP referallar, sovrinlar |
| `payment` | Pul to'lovi -> tanga (Click/Payme/Uzcard/Card), webhook, idempotency |
| `admin` | Kitob/film qo'shish, narx, bloklash, statistika, sovg'a, audit |
| `learning` | Matn/audio xatcho'p, fikr-baho, test, PDF sertifikat |
| `wallet` | Tanga, kunlik bonus, tranzaksiyalar, premium |
| `notification` | Yangi kitob haqida ilova ichidagi xabarlar, o'qilmaganlar soni, sozlama |

## ID tartibi

- Oddiy foydalanuvchi: `100, 101, ... 999, 1000, ...` (`user_public_id_seq`)
- Admin: `10, 11, ... 99` (`admin_public_id_seq`)
- Super admin: `99` — birinchi ishga tushirishda `Bootstrap` yaratadi.
- Ichki identifikator sifatida `UUID` ishlatiladi; tashqi ko'rinishda faqat `publicId`.

## Tanga iqtisodiyoti

- Yangi foydalanuvchi promo kod kiritadi -> kod egasiga `referral_bonus_coins` tanga.
- Har bir tanga harakati `coin_transactions` ga yoziladi (manfiy/musbat + `balance_after`).
- To'lov qilinganda `payments` yozuvi yaratilib, tasdiqlangach hisobga tanga qo'shiladi.
- Tanga bilan: pullik kitob yoki premium plan sotib olinadi.
- Admin sovg'a qilishi ham alohida tranzaksiya sifatida qayd etiladi.
- **Kunlik bonus:** tizimga kirganda avtomatik beriladi (yoki `POST /me/daily-bonus`). Ketma-ket 1-kun 5, 2-kun 10, ... 10-kun 50 tanga. **2 kun ketma-ket kirmasaga ketma-ketlik 1-kunga qaytadi.**

Barcha summalar `app_settings` jadvalidan olinadi (qattiq kod yo'q).

## Ishga tushirish

### 1) Bazani tayyorlash

```powershell
docker compose up -d        # PostgreSQL + MinIO
```

Agar Docker bo'lmasa, `scripts/start-db.ps1` portativ PostgreSQL 16 ni ishga tushiradi
(`NETWORK SERVICE` hisobidan, admin huquqi bilan ishlamaydi) va `tafakkur` bazasini yaratadi.
`docker-compose.yml` dagi ma'lumotlar: `tafakkur / tafakkur_dev` (mahalliy skript `trust` auth ishlatadi).

### 2) Backend'ni yig'ish va ishga tushirish

Avval `.env.example` ni `.env` ga nusxalab, barcha maxfiy qiymatlarni to'ldiring (`.env` Git'ga kirmaydi):

```powershell
Copy-Item .env.example .env
notepad .env
```

So'ngra:

```powershell
$gradle = "$env:TEMP\opencode\gradle-8.10.2\bin\gradle.bat"
& $gradle bootJar            # build\libs\tafakkur-backend-0.1.0.jar
$envFile = ".env"; Get-Content $envFile | ForEach-Object { if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*?)\s*$') { [Environment]::SetEnvironmentVariable($matches[1], $matches[2], "Process") } }
java -jar "build\libs\tafakkur-backend-0.1.0.jar"
```

`scripts\start-db.ps1`, `scripts\start-backend.ps1` va smoke-testlar `.env` ni o'zlari o'qiydi.

Muhit o'zgaruvchilari (`.env` da belgilanadi):

| O'zgaruvchi | Izoh |
|---|---|
| `DB_URL` | Baza manzili |
| `DB_USER` / `DB_PASSWORD` | Baza kirishi |
| `JWT_SECRET` | **Kamida 32 baytlik tasodifiy kalit (majburiy)** |
| `ADMIN_PHONE` / `ADMIN_PASSWORD` | Super admin (public_id=99), birinchi ishga tushirishda yaratiladi |
| `PAYMENT_WEBHOOK_SECRET` | Webhook HMAC kaliti |
| `CORS_ORIGINS` | Ruxsat etilgan manbalar |
| `STORAGE_PATH` | Fayllar saqlanadigan papka |
| `TFAKKUR_SVC_PASSWORD` | Faqat Windows dagi mahalliy xizmat hisobi paroli |

Flyway migratsiyalari ishga tushirishda avtomatik bajariladi (`V1` sxema, `V2` seed, `V3` yangi funksiyalar, `V4` bildirishnomalar, `V5` kitob turlari va yuklash).

**Uyqu/tizim qayta ishga tushishi uchun (tavsiya etiladi):**

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\start-db.ps1        # PostgreSQL
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\start-backend.ps1   # Backend
```

Ikkala skript `tafakkur-postgres` va `tafakkur-backend` rejalashtirilgan vazifalarini
`AtStartup` + `AtLogOn` triggerlari, `Wake` (uyqudan uyg'otish), cheksiz ish vaqti va
qayta ishga tushirish (3 marta) bilan yaratadi. Shu sababli server sessiya vaqtiga
bog'liq bo'lmaydi. Eslatma: kompyuter **to'liq uyqu holatida** lokal server javob bera
olmaydi — uzluksiz ishlash uchun VPS/server kerak.

### 3) Tekshirish

```powershell
powershell -File scripts\smoke-test.ps1           # asosiy oqimlar
powershell -File scripts\smoke-test-extended.ps1  # referal, profil, premium, media, xatcho'p, baho, test, sertifikat, kunlik bonus, bildirishnoma, kitob turlari, yuklash
```

`GET /health` → `{"status":"UP", ...}`. Sinovlar tasdiqlagan:

- ro'yxatdan o'tish (avtomatik `publicId`, 20 ta xush kelibsiz tanga), login/refresh, super admin (`publicId=99`)
- promo kod (minimal 6 belgi), referer'ga tanga, noto'g'ri kodning rad etilishi
- profil/parol o'zgartirish, foydalanuvchini bloklash (login → 403)
- pullik kitob xaridi, tanga hisobi, premium sovg'a va planlar
- PDF/audio/film uchun HMAC-imzolangan vaqtli URL, premiumsiz kirish → 403
- Kunlik bonus (kuniga 1 marta, ikkinchi urinish → 409)
- Muallif bo'yicha kitoblar, matn/audio xatcho'pi, fikr va 1-5 baho (kitob reytingi avtomatik yangilanadi)
- Kitobni tugatish, test, 100% natijada yuklab olinadigan PDF sertifikat
- Flyway `V1`+`V2`+`V3`+`V4`+`V5` migratsiyalari va barcha API javoblari

API hujjatlari: **Swagger UI** — `http://localhost:8080/swagger-ui/index.html`, JSON — `http://localhost:8080/v3/api-docs`. Qisqa ro'yxat: `docs/API.md`.

## Hujjatlar

- `docs/ARCHITECTURE.md` — modullar, oqimlar, xavfsizlik
- `docs/API.md` — endpointlar ro'yxati
- `db/migrations/V1__init.sql` — PostgreSQL sxemasi
- `db/migrations/V2__seed.sql` — boshlang'ich plan va sovrinlar
- `db/migrations/V3__features.sql` — xatcho'p, baho, test/sertifikat, kunlik bonus
- `db/migrations/V4__notifications.sql` — yangi kitob bildirishnomalari
- `db/migrations/V5__book_types_uploads.sql` — kitob turlari, video havola, 2 kunlik bonus imtiyozi
- `docker-compose.yml` — mahalliy PostgreSQL + MinIO

## Keyingi qadamlar

1. ✅ JDK 17 + Gradle 8.10.2 bilan yig'ish va kompilyatsiya.
2. ✅ PostgreSQL 16 + Flyway migratsiyalari, bootstrap super admin.
3. ✅ Asosiy va kengaytirilgan API sinovlari (ikki skript ham o'tadi).
4. ✅ Xatcho'p, muallif kitoblari, fikr/baho, test + PDF sertifikat, kunlik bonus.
5. ✅ Yangi kitob bildirishnomasi: avtomatik xabar, o'qilmaganlar soni, sozlama.
6. ✅ Kitob turlari (darslik/adabiy/qo'shimcha), admin PDF/audio/video yuklash, Telegram video havolasi.
7. Haqiqiy to'lov provideri (Click/Payme/Uzcard) adapteri — hozir `payUrl` placeholder.
8. TTS navbati va 6000+ kitob bulk import (`POST /api/v1/admin/books/import`).
9. Production: `JWT_SECRET`, admin paroli, `PAYMENT_WEBHOOK_SECRET` ni almashtirish;
   TLS/terminatsiya va monitoring qo'shish.

> Eslatma: 6000+ kitob kontenti hozircha yuklanmaydi — admin keyinchalik bulk import endpoint orqali qo'shadi.
