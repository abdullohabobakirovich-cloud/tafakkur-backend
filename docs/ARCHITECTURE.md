# Tafakkur Backend — Arxitektura

## 1. Umumiy ko'rinish

```
Client (mobile/web)  ---HTTPS--->  API (Spring Boot / Kotlin)
                                      |
                    +-----------------+-----------------+
                    |                 |                 |
              PostgreSQL        Object storage     Redis (keyin)
            (ma'lumot + FTS)    (PDF/audio/video)   (cache/rate-limit)
```

Frontend bilan shartnoma — **REST JSON**, base path `/api/v1`. Barcha xatolar yagona formatda:

```json
{ "timestamp": "...", "status": 400, "code": "PROMO_CODE_INVALID", "message": "...", "path": "/api/v1/auth/register" }
```

## 2. Paketlar

```
com.tafakkur.backend
├── common        // error handler, audit, pagination, config properties
├── security      // JWT filter, PasswordEncoder, SecurityConfig, CurrentUser
├── auth          // register/login/refresh, promo code apply
├── user          // profile, avatar, password, public id
├── catalog       // books, authors, categories, tags, media keys
├── search        // full-text search, trending, recommendations
├── wallet        // coins, ledger, daily bonus, purchases, premium
├── referral      // promo codes, bonuses, top list, prizes
├── learning      // bookmarks, reviews, quiz attempts, PDF certificates
├── notification  // new-book in-app notifications, unread count, settings
├── payment       // gateway adapter, webhook, money -> coins
├── config        // signed file URLs, storage, settings
└── admin         // admin-only endpoints, stats, audit, quiz editor
```

## 3. Foydalanuvchi va admin ID

- `users.id` — ichki UUID (hech qachon client'ga chiqmaydi).
- `users.public_id` — ko'rinadigan raqam.
  - `USER`: `100` dan boshlab ketma-ket (`user_public_id_seq`).
  - `ADMIN/SUPER_ADMIN`: `10` dan `99` gacha (`admin_public_id_seq`).
- Admin yaratish faqat `SUPER_ADMIN` (public_id = 99) tomonidan.
- Check constraint bazada ham bor: noto'g'ri rol/ID kombinatsiyasi kiritilmaydi.

## 4. Ro'yxatdan o'tish oqimi (referal bilan)

1. Client: `POST /auth/register` → `{phone, password, fullName, promoCode?}`.
2. Server parolni BCrypt bilan xeshlaydi, `public_id = nextval(user_public_id_seq)` oladi.
3. `referral_code` generatsiya qilinadi (kamida 6 belgi, masalan `TAF7K2Q9`), unique.
4. Agar `promoCode` berilgan bo'lsa:
   - kod egasi topiladi, o'z-o'zini referal qilish taqiqlanadi;
   - `referral_rewards` yozuvi (unique: referred_user) qo'shiladi;
   - `referrer.coins` ga `referral_bonus_coins` qo'shiladi va `coin_transactions` yoziladi;
   - yangi foydalanuvchiga `signup_bonus_coins` (sozlama) beriladi.
5. Response: JWT access/refresh + foydalanuvchi profili (publicId, coins, referralCode).

> Referal mukofoti **faqat bir marta** beriladi (`UNIQUE(referred_user_id)` + transaktsiya ichida row lock).

## 5. Tanga va to'lov

- `coin_transactions` — yagona "buxgalteriya" jurnali: `amount` (+/-), `type`, `balance_after`.
- `users.coins` — tezkor ko'rinish uchun keshlangan balans; har o'zgarish `SELECT ... FOR UPDATE` bilan qulflanadi.
- To'lov:
  1. `POST /payments` → provider bo'yicha `payments` yozuvi `PENDING`.
  2. Foydalanuvchi to'laydi; provider `POST /payments/webhook/{provider}` chaqiradi.
  3. Webhook imzosi tekshiriladi; `(provider, external_id)` bo'yicha **idempotent**.
  4. `status=SUCCESS` bo'lganda `amount_money` → `coins_granted` (`app_settings.money_to_coin_rate`) va hisobga tanga qo'shiladi.
- Pullik kitob: `POST /books/{id}/purchase` → tanga yechiladi, `user_book_access` yoziladi.
- Premium: `POST /premium/purchase {planId}` → tanga yechiladi, `user_premium.expires_at` uzaytiriladi.
- Admin sovg'asi: `POST /admin/users/{id}/premium-gift` yoki `/coins-gift`.

## 6. Kitob katalogi va media

- Kitob: `title, author, description, cover_key, pdf_key, audio_key, film_key, cartoon_key, is_paid, price_coins, premium_only, published`.
- Fayllar to'g'ridan-to'g'ri berilmaydi: API **imzolangan vaqtli URL** qaytaradi (`GET /books/{id}/read`, `/audio`, `/media`).
- 6000+ kitob uchun: `POST /admin/books/import` (JSON/CSV, 500 tadan partiya), keyinchalik alohida `book_import_jobs` jadvali bilan kengaytiriladi.
- Audio ikki xil bo'lishi mumkin: tayyor `audio_key` yoki TTS navbati (`tts_status`), ammo TTS ishlovi 2-bosqich.

## 7. Qidiruv va tavsiya

- `books.search_document` — `tsvector` (title A, author B, description C), `pg_trgm` bilan xato/yozilish farqiga chidamli.
- `search_queries` — har bir so'rov yoziladi → `GET /search/trending` (oxirgi 7 kun, eng ko'p).
- `GET /books/recommended`: foydalanuvchi o'qiganjanrlar + oxirgi 7 kunda eng ko'p ochilgan kitoblar aralashmasi.
- Kitob ochilishi `book_views` ga yoziladi (anonim ham bo'lishi mumkin).

## 8. Admin va xavfsizlik

- `ROLE_ADMIN`, `ROLE_SUPER_ADMIN` faqat admin endpointlariga kiradi; `public_id` 2 xonali.
- Har bir admin harakati `audit_logs` ga yoziladi (kim, nima, qachon, JSON details).
- Bloklangan foydalanuvchi barcha API'larda 403 oladi (JWT filter tekshiradi).
- Rate limit: login, register, promo apply, search (keyin Redis bilan).
- Parol faqat BCrypt xesh; refresh token bazada saqlanadi va revoking qilinadi.

## 9. Sovrinlar va TOP referallar

- `prizes`: `required_referrals`, `stock`, `price` (ma'lumot uchun).
- `v_top_referrers` view: `referrer_id, referral_count, total_earned`.
- `prize_awards`: admin sovrin beradi → `status` (`PENDING`, `DELIVERED`).

## 10. O'qishni chuqurlashtirish (V3)

- **Xatcho'p:** `bookmarks` jadvalida `(user, book, kind)` bo'yicha yagona yozuv; `TEXT` uchun belgi/paget offset, `AUDIO` uchun sekund saqlanadi. Eski `user_library.bookmark` saqlanib qoladi (orqa moslik).
- **Muallif:** `author` erkin matn bo'lgani uchun alohida jadval yo'q; `GET /books/by-author?author=` shunchaki `lower(author)` bo'yicha aniq moslik qidiradi. Qidiruv panelidan `GET /search?q=...` ham ishlaydi.
- **Fikr/baho:** `book_reviews` da `(user, book)` unique; trigger `books.rating_avg`/`rating_count` ni avtomatik yangilaydi. Admin fikrni o'chirishi mumkin.
- **Test va sertifikat:** admin `PUT /admin/books/{id}/quiz` orqali savollarni yuklaydi (to'g'ri javob indeksi faqat admin API'da). Foydalanuvchi avval `POST /books/{id}/complete` qiladi, keyin testni topshiradi. 100% (yoki admin belgilagan `passingScore`) natijada `certificates` yozuvi va PDFBox + ichiga kiritilgan DejaVu Sans shrifti bilan haqiqiy PDF yaratiladi; fayl imzolangan URL orqali olinadi.
- **Kunlik bonus:** `users.bonus_streak` + `last_bonus_date`; kirish paytida avtomatik yoki `POST /me/daily-bonus`. Keyinchalik foydalanuvchi talabi bilan imtiyoz 2 kunga oshirildi: 2 kun ketma-ket kirmasa `streak = 1`. Summalar `app_settings` dan olinadi.

## 11. Bildirishnomalar (V4)

- `notifications` jadvali: `(user_id, type, title, body, book_id, data jsonb, is_read, created_at)`.
- Admin `POST /admin/books` (va bulk import) orqali kitob qo'shganda `NotificationService.notifyNewBook()` chaqiriladi: `new_book_notifications = true` va bloklanmagan barcha foydalanuvchilarga `NEW_BOOK` xabari yoziladi. Kitob yaratish javobida `notifications` soni qaytariladi.
- Foydalanuvchi `GET /notifications` da o'z xabarlarini va `unreadCount` ni oladi; `POST /notifications/{id}/read`, `POST /notifications/read-all`, `DELETE /notifications/{id}` mavjud.
- `PATCH /notifications/settings` orqali yangi kitob xabarlarini o'chirish/yoqish mumkin (`users.new_book_notifications`).
- Xabarlar faqat ilova ichida (in-app); push/email hozircha yo'q — frontend ularni `unread-count` orqali ko'rsatishi mumkin.

## 12. Kitob turlari va media yuklash (V5)

- `books.book_type` (`DARSLIK`, `ADABIY`, `QOSHIMCHA`) bosh sahifadagi uch bo'limga mos keladi. `GET /books/types` va `GET /books/by-type?type=` orqali olinadi; admin `bookType` maydoni bilan belgilaydi (bo'sh bo'lsa `ADABIY`).
- `POST /admin/books/{id}/upload/{kind}` (`cover|pdf|audio|film|cartoon`) faylni `StorageService` orqali diskka yozadi va tegishli kalitni kitobga biriktiradi (maks. 200 MB). Fayllar avvalgidek HMAC-imzolangan vaqtli URL bilan olinadi.
- `books.film_url` — Telegram kanalidagi video havolasi. Backend uni saqlaydi va `/books/{id}/media` hamda `/books/{id}/read` javobida qaytaradi; video ilova ichidagi pleerda ko'rsatiladi (backend Telegram’ga proxy qilmaydi).
- `app_settings.daily_bonus_grace_days = 2` — ketma-ketlik 2 kungacha saqlanadi, undan keyin 1-kunga qaytadi.

## 13. Bosqichlar

1. **Baza + auth + user + referral** (bazadan boshlanadigan asos).
2. Catalog + search + o'qish/audio URL.
3. Wallet + payment webhook + premium.
4. Admin + statistika + audit.
5. V3: xatcho'p, fikr/baho, kitob testi + PDF sertifikat, kunlik bonus.
6. V4: yangi kitob bildirishnomalari; V5: kitob turlari, yuklash, 2 kunlik bonus imtiyozi.
7. Bulk import + TTS navbati (agar kerak bo'lsa).
