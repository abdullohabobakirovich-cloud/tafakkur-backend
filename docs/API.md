# Tafakkur API (v1)

Base URL: `https://<server>/api/v1` · Format: `application/json` · Auth: `Authorization: Bearer <accessToken>`

## Auth

| Method | Endpoint | Tavsif |
|---|---|---|
| POST | `/auth/register` | `{phone, email?, password, fullName, promoCode?}` — `publicId` 100 dan boshlanadi, referral kod yaratiladi |
| POST | `/auth/login` | `{phone, password}` → access + refresh |
| POST | `/auth/refresh` | `{refreshToken}` |
| POST | `/auth/logout` | Refresh token o'chiriladi |
| POST | `/auth/forgot-password` | Keyin: SMS/OTP |
| POST | `/auth/reset-password` | Keyin |

## Foydalanuvchi

| Method | Endpoint | Tavsif |
|---|---|---|
| GET | `/me` | Profil (publicId, coins, referralCode, bonusStreak, lastBonusDate) |
| PATCH | `/me` | `{fullName?, avatarKey?}` |
| POST | `/me/avatar` | `multipart/form-data` — rasm yuklash |
| PATCH | `/me/password` | `{oldPassword, newPassword}` |
| GET | `/me/referral` | `{code, count, earnedCoins}` |
| GET | `/me/transactions?page=&size=` | Tanga tarixi |
| GET | `/me/daily-bonus` | Kunlik bonus holati: `{claimedToday, streak, nextAmount}` |
| POST | `/me/daily-bonus` | Bugunlik tanga bonusni olish (kuniga 1 marta) |
| GET | `/me/library` | Sotib olingan kitoblar |
| GET | `/me/certificates` | Foydalanuvchi sertifikatlari (yuklab olish URLlari bilan) |
| GET | `/premium/me` | Premium holati: `{active, expiresAt}` |

## Bildirishnomalar

Yangi kitob admin tomonidan qo'shilganda xabarlar avtomatik yaratiladi (faqat sozlamasi yoqilgan, bloklanmagan foydalanuvchilarga).

| Method | Endpoint | Tavsif |
|---|---|---|
| GET | `/notifications?page=&size=` | Xabarlar: `{content, unreadCount, page}` |
| GET | `/notifications/unread-count` | O'qilmagan xabarlar soni |
| POST | `/notifications/{id}/read` | Bitta xabarni o'qilgan deb belgilash |
| POST | `/notifications/read-all` | Barcha xabarlarni o'qilgan deb belgilash |
| DELETE | `/notifications/{id}` | Xabarni o'chirish |
| GET | `/notifications/settings` | `{newBookNotifications}` |
| PATCH | `/notifications/settings` | `{newBookNotifications: true/false}` — yangi kitob xabarlarini yoqish/o'chirish |

Kitob yaratish javobida `notifications` maydoni yuborilgan xabarlar sonini ko'rsatadi.

## Kitoblar va o'qish

| Method | Endpoint | Tavsif |
|---|---|---|
| GET | `/books?q=&categoryId=&paid=&page=&size=` | Katalog |
| GET | `/books/types` | Bosh sahifa kitob turlari: `DARSLIK`, `ADABIY`, `QOSHIMCHA` |
| GET | `/books/by-type?type=DARSLIK&page=&size=` | Shu turdagi kitoblar (bosh sahifa bo‘limi) |
| GET | `/books/by-author?author=&page=&size=` | Muallif nomiga bosilganda — shu muallifning barcha kitoblari |
| GET | `/books/{id}` | Kitob tafsiloti |
| GET | `/books/popular?limit=10` | Eng ko'p ochilganlar |
| GET | `/books/recommended?limit=10` | Tavsiya etilganlar |
| GET | `/books/{id}/read` | Imzolangan PDF URL (huquq tekshiriladi) |
| GET | `/books/{id}/audio` | Imzolangan audio URL |
| GET | `/books/{id}/media` | `{pdf?, audio?, film?, filmUrl?, cartoon?, ttsReady}` — `filmUrl` Telegram kanalidagi video havolasi |
| GET | `/books/{id}/access` | `{allowed, hasPdf, hasAudio, hasFilm, hasCartoon}` |
| POST | `/books/{id}/purchase` | Tanga bilan sotib olish |
| POST | `/books/{id}/favorite` | Sevimlilar |
| POST | `/books/{id}/view` | Ko'rishlar sonini hisoblash |
| PATCH | `/books/{id}/progress` | `{page, percent, bookmark?}` |
| GET | `/books/{id}/bookmarks` | Matn va audio xatcho'plari ro'yxati |
| PUT | `/books/{id}/bookmarks` | `{kind: TEXT\|AUDIO, position, page?, note?}` — xatcho'p qo'yish/yangilash |
| DELETE | `/books/{id}/bookmarks/{kind}` | Xatcho'pni o'chirish |
| POST | `/books/{id}/reviews` | `{rating: 1-5, comment?}` — baho/fikr (kitob olingan bo'lishi kerak) |
| GET | `/books/{id}/reviews?page=&size=` | Fikrlar ro'yxati |
| DELETE | `/books/{id}/reviews` | O'z fikrini o'chirish |
| POST | `/books/{id}/complete` | Kitobni tugatganlikni belgilash |
| GET | `/books/{id}/quiz` | Test savollari (faqat tugatganlarga, to'g'ri javoblar yuborilmaydi) |
| POST | `/books/{id}/quiz/attempt` | `{answers: [0,1,...]}` → natija va 100% bo'lsa sertifikat |
| GET | `/certificates/{id}` | Sertifikat tafsiloti va imzolangan PDF havolasi |
| GET | `/api/v1/files/{key}?exp=&sig=` | Imzolangan fayl (PDF/audio/video), 1 soat amal qiladi. Kalit ichidagi `/` ham qo'llab-quvvatlanadi (mas. `books/kitob.pdf`) |

## Qidiruv

| Method | Endpoint | Tavsif |
|---|---|---|
| GET | `/search?q=&page=&size=` | To'liq matnli + trgm qidiruv |
| GET | `/search/suggest?q=` | Tezkor takliflar |
| GET | `/search/trending?limit=10` | Eng ko'p qidirilganlar (7 kun) |

## Referal va sovrinlar

| Method | Endpoint | Tavsif |
|---|---|---|
| GET | `/referrals/top?limit=20` | TOP referal yig'uvchilar |
| GET | `/prizes` | Sovrinlar ro'yxati |

## To'lov va premium

| Method | Endpoint | Tavsif |
|---|---|---|
| POST | `/payments` | `{amountMoney, provider}` → `paymentId, payUrl` |
| POST | `/payments/webhook/{provider}` | Provider tasdiqi (imzo + idempotent) |
| GET | `/payments/{id}` | To'lov holati |
| GET | `/premium/plans` | Premium narxlari (tanga) |
| POST | `/premium/purchase` | `{planId}` |

## Admin (faqat 2 xonali ID)

| Method | Endpoint | Tavsif |
|---|---|---|
| POST | `/admin/books` | Kitob qo'shish |
| PUT | `/admin/books/{id}` | Tahrirlash, narx, premium flag |
| DELETE | `/admin/books/{id}` | O'chirish (arxiv) |
| POST | `/admin/books/import` | Bulk JSON/CSV yuklash |
| PATCH | `/admin/books/{id}/media` | PDF/audio/film/multfilm kalitlari va `filmUrl` |
| POST | `/admin/books/{id}/upload/{kind}` | `multipart/form-data` — fayl yuklash: `kind = cover\|pdf\|audio\|film\|cartoon` (maks. 200 MB) |
| PUT | `/admin/books/{id}/quiz` | `{title?, passingScore, isActive, questions: [{prompt, options, correctIndex, explanation?}]}` |
| GET | `/admin/books/{id}/quiz` | Testni to'g'ri javoblar bilan ko'rish |
| DELETE | `/admin/books/{id}/quiz` | Testni o'chirish |
| GET | `/admin/reviews?page=&size=` | Fikrlarni moderatsiya qilish |
| DELETE | `/admin/reviews/{id}` | Fikrni o'chirish |
| GET | `/admin/users?q=&blocked=&page=` | Foydalanuvchilar |
| PATCH | `/admin/users/{publicId}/block` | `{blocked: true/false}` — bloklash va blokdan chiqarish |
| POST | `/admin/users/{publicId}/coins-gift` | `{amount, reason}` |
| POST | `/admin/users/{publicId}/premium-gift` | `{days, planId?}` |
| GET | `/admin/stats` | Foydalanuvchi/kitob/to'lov/referal statistikasi |
| GET/POST/PATCH/DELETE | `/admin/prizes` | Sovrinlar |
| GET | `/admin/payments` | To'lovlar |
| GET | `/admin/audit-logs` | Admin harakatlari |
| POST | `/admin/premium-plans?code=&name=&priceCoins=&durationDays=&isActive=` | Premium plan qo'shish/tahrirlash (ro'yxat: `GET /premium/plans`) |
| POST | `/admin/admins` | **Faqat SUPER_ADMIN** — admin yaratish (10..99) |

## Xatolar

`400 VALIDATION_ERROR`, `401 UNAUTHORIZED`, `403 FORBIDDEN`, `404 NOT_FOUND`, `409 CONFLICT`, `429 RATE_LIMITED`.

Referalga oid: `PROMO_CODE_INVALID`, `SELF_REFERRAL_FORBIDDEN`, `ALREADY_REFERRED`.
Kitobga oid: `BOOK_NOT_PURCHASED`, `INSUFFICIENT_COINS`, `PREMIUM_REQUIRED`.
Yangi: `INVALID_BOOKMARK_KIND`, `BOOKMARK_NOT_FOUND`, `REVIEW_NOT_FOUND`, `QUIZ_NOT_FOUND`, `QUIZ_INACTIVE`, `QUIZ_EMPTY`, `ANSWERS_COUNT_INVALID`, `ANSWER_INDEX_INVALID`, `CERTIFICATE_NOT_FOUND`, `DAILY_BONUS_ALREADY_CLAIMED`, `NOTIFICATION_NOT_FOUND`.

Kunlik bonus: kirish paytida avtomatik olinadi; qo'shimcha ravishda `POST /me/daily-bonus` ham bor. **2 kun ketma-ket kirmasa ketma-ketlik 1-kunga qaytadi** (`daily_bonus_grace_days=2`). Standart: 1-kun 5, 2-kun 10, ... 10-kun 50 tanga (`app_settings` orqali o'zgartiriladi).
