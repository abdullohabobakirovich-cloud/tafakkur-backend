-- Boshlang'ich premium planlar va sovrinlar.
INSERT INTO premium_plans (code, name, price_coins, duration_days, is_active) VALUES
    ('WEEK',  '1 hafta Premium',  100,  7,  true),
    ('MONTH', '1 oy Premium',     350, 30,  true),
    ('YEAR',  '1 yil Premium',   3500, 365, true),
    ('GIFT',  'Sovga Premium',      0, 30,  true)
ON CONFLICT (code) DO NOTHING;

INSERT INTO prizes (title, description, required_referrals, stock, is_active) VALUES
    ('1 oy Premium',      'Referal sovg''asi — 1 oy premium',  5, 100, true),
    ('500 ilova tangasi', 'Tangalar hisobga qo''shiladi',     10, 100, true),
    ('1 yil Premium',     'Eng yaxshi referallar uchun',     50,  10, true)
ON CONFLICT DO NOTHING;
