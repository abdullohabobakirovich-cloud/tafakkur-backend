-- V5: kitob turlari (bosh sahifa), video havola va kunlik bonus uchun 2 kunlik imtiyoz.

ALTER TABLE books ADD COLUMN book_type varchar(20) NOT NULL DEFAULT 'ADABIY';
ALTER TABLE books ADD CONSTRAINT books_book_type_check
    CHECK (book_type IN ('DARSLIK','ADABIY','QOSHIMCHA'));

ALTER TABLE books ADD COLUMN film_url varchar(500);

INSERT INTO app_settings (key, value, description) VALUES
    ('daily_bonus_grace_days', '2'::jsonb, 'Ketma-ketlik saqlanadigan o''tkazib yuborish kunlari (2 kundan keyin 1-kunga qaytadi)')
ON CONFLICT (key) DO NOTHING;
