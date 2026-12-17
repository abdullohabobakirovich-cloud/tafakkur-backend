-- Tafakkur backend — initial schema (PostgreSQL 16)
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS citext;

-- ---------- Enumlar varchar + CHECK bilan (Hibernate 6 bilan mos) ----------

-- ---------- Public ID sequences ----------
CREATE SEQUENCE user_public_id_seq START WITH 100 MINVALUE 100;
CREATE SEQUENCE admin_public_id_seq START WITH 10 MINVALUE 10 MAXVALUE 99;

-- ---------- App settings (no hardcoded money/coins) ----------
CREATE TABLE app_settings (
    key         varchar(80) PRIMARY KEY,
    value       jsonb NOT NULL,
    description text,
    updated_at  timestamptz NOT NULL DEFAULT now()
);

INSERT INTO app_settings (key, value, description) VALUES
    ('signup_bonus_coins',      '20'::jsonb,  'Yangi foydalanuvchiga beriladigan tanga'),
    ('referral_bonus_coins',    '50'::jsonb,  'Referal uchun kod egasiga beriladigan tanga'),
    ('money_to_coin_rate',      '1'::jsonb,   '1 pul birligiga beriladigan tanga soni'),
    ('search_trending_days',    '7'::jsonb,   'Eng ko''p qidirilganlar hisoblanadigan kunlar'),
    ('referral_code_length',    '8'::jsonb,   'Generatsiya qilinadigan promo kod uzunligi');

-- ---------- Users ----------
CREATE TABLE users (
    id              uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    public_id       integer NOT NULL,
    role            varchar(20) NOT NULL DEFAULT 'USER' CHECK (role IN ('USER','ADMIN','SUPER_ADMIN')),
    phone           varchar(32) UNIQUE NOT NULL,
    email           citext UNIQUE,
    password_hash   varchar(100) NOT NULL,
    full_name       varchar(150) NOT NULL,
    avatar_key      varchar(512),
    coins           bigint NOT NULL DEFAULT 0 CHECK (coins >= 0),
    referral_code   varchar(16) UNIQUE NOT NULL CHECK (char_length(referral_code) >= 6),
    referred_by     uuid REFERENCES users(id),
    is_blocked      boolean NOT NULL DEFAULT false,
    last_login_at   timestamptz,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT users_public_id_check CHECK (
        (role = 'USER' AND public_id >= 100)
        OR (role IN ('ADMIN', 'SUPER_ADMIN') AND public_id BETWEEN 10 AND 99)
    )
);
CREATE INDEX idx_users_referred_by ON users(referred_by);
CREATE INDEX idx_users_public_id ON users(public_id);

CREATE TABLE refresh_tokens (
    id          uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id     uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash  varchar(100) UNIQUE NOT NULL,
    expires_at  timestamptz NOT NULL,
    revoked_at  timestamptz,
    created_at  timestamptz NOT NULL DEFAULT now()
);

-- ---------- Wallet ----------
CREATE TABLE coin_transactions (
    id            bigserial PRIMARY KEY,
    user_id       uuid NOT NULL REFERENCES users(id),
    amount        bigint NOT NULL CHECK (amount <> 0),
    type          varchar(30) NOT NULL CHECK (type IN ('SIGNUP_BONUS','REFERRAL_BONUS','PAYMENT_TOPUP','BOOK_PURCHASE','PREMIUM_PURCHASE','ADMIN_GIFT','REFUND')),
    balance_after bigint NOT NULL CHECK (balance_after >= 0),
    reference_id  varchar(100),
    description   text,
    created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_coin_tx_user_created ON coin_transactions(user_id, created_at DESC);

CREATE TABLE referral_rewards (
    id              bigserial PRIMARY KEY,
    referrer_id     uuid NOT NULL REFERENCES users(id),
    referred_user_id uuid NOT NULL UNIQUE REFERENCES users(id),
    promo_code      varchar(16) NOT NULL,
    coins           bigint NOT NULL CHECK (coins > 0),
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_ref_rewards_referrer ON referral_rewards(referrer_id);

CREATE TABLE prizes (
    id                  uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    title               varchar(200) NOT NULL,
    description         text,
    required_referrals  integer NOT NULL CHECK (required_referrals >= 0),
    stock               integer NOT NULL DEFAULT 0 CHECK (stock >= 0),
    image_key           varchar(512),
    is_active           boolean NOT NULL DEFAULT true,
    created_at          timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE prize_awards (
    id          uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id     uuid NOT NULL REFERENCES users(id),
    prize_id    uuid NOT NULL REFERENCES prizes(id),
    awarded_by  uuid REFERENCES users(id),
    status      varchar(20) NOT NULL DEFAULT 'PENDING',
    created_at  timestamptz NOT NULL DEFAULT now()
);

-- ---------- Catalog ----------
CREATE TABLE categories (
    id      uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    name    varchar(120) UNIQUE NOT NULL,
    parent_id uuid REFERENCES categories(id)
);

CREATE TABLE tags (
    id      uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    name    varchar(80) UNIQUE NOT NULL
);

CREATE TABLE books (
    id             uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    title          text NOT NULL,
    author         text NOT NULL,
    description    text,
    category_id    uuid REFERENCES categories(id),
    cover_key      varchar(512),
    pdf_key        varchar(512),
    audio_key      varchar(512),
    film_key       varchar(512),
    cartoon_key    varchar(512),
    tts_status     varchar(20) NOT NULL DEFAULT 'NONE' CHECK (tts_status IN ('NONE','QUEUED','READY','FAILED')),
    is_paid        boolean NOT NULL DEFAULT false,
    price_coins    bigint NOT NULL DEFAULT 0 CHECK (price_coins >= 0),
    premium_only   boolean NOT NULL DEFAULT false,
    is_published   boolean NOT NULL DEFAULT true,
    created_by     uuid REFERENCES users(id),
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    search_document tsvector GENERATED ALWAYS AS (
        setweight(to_tsvector('simple', coalesce(title, '')), 'A') ||
        setweight(to_tsvector('simple', coalesce(author, '')), 'B') ||
        setweight(to_tsvector('simple', coalesce(description, '')), 'C') ||
        setweight(to_tsvector('russian', coalesce(title, '') || ' ' || coalesce(author, '')), 'B')
    ) STORED
);
CREATE INDEX idx_books_search ON books USING gin(search_document);
CREATE INDEX idx_books_title_trgm ON books USING gin(title gin_trgm_ops);
CREATE INDEX idx_books_category ON books(category_id);
CREATE INDEX idx_books_published ON books(is_published);

CREATE TABLE book_tags (
    book_id uuid NOT NULL REFERENCES books(id) ON DELETE CASCADE,
    tag_id  uuid NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
    PRIMARY KEY (book_id, tag_id)
);

CREATE TABLE book_views (
    id         bigserial PRIMARY KEY,
    book_id    uuid NOT NULL REFERENCES books(id) ON DELETE CASCADE,
    user_id    uuid REFERENCES users(id),
    viewed_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_book_views_book_time ON book_views(book_id, viewed_at DESC);

CREATE TABLE user_book_access (
    id         uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id    uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    book_id    uuid NOT NULL REFERENCES books(id) ON DELETE CASCADE,
    source     varchar(30) NOT NULL CHECK (source IN ('FREE','COIN_PURCHASE','PREMIUM','ADMIN_GIFT')),
    granted_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, book_id)
);

CREATE TABLE user_library (
    id          uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id     uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    book_id     uuid NOT NULL REFERENCES books(id) ON DELETE CASCADE,
    is_favorite boolean NOT NULL DEFAULT false,
    last_page   integer NOT NULL DEFAULT 0,
    percent     integer NOT NULL DEFAULT 0 CHECK (percent BETWEEN 0 AND 100),
    bookmark    text,
    updated_at  timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, book_id)
);

CREATE TABLE search_queries (
    id         bigserial PRIMARY KEY,
    user_id    uuid REFERENCES users(id),
    query      text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_search_queries_time ON search_queries(created_at DESC);

-- ---------- Premium ----------
CREATE TABLE premium_plans (
    id            uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    code          varchar(40) UNIQUE NOT NULL,
    name          varchar(120) NOT NULL,
    price_coins   bigint NOT NULL CHECK (price_coins >= 0),
    duration_days integer NOT NULL CHECK (duration_days > 0),
    is_active     boolean NOT NULL DEFAULT true
);

CREATE TABLE user_premium (
    id         uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id    uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    plan_id    uuid REFERENCES premium_plans(id),
    starts_at  timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    source     varchar(30) NOT NULL DEFAULT 'PURCHASE'
);
CREATE INDEX idx_user_premium_user ON user_premium(user_id, expires_at DESC);

-- ---------- Payments ----------
CREATE TABLE payments (
    id                       uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id                  uuid NOT NULL REFERENCES users(id),
    provider                 varchar(30) NOT NULL, -- CLICK | PAYME | UZCARD | CARD
    external_id              varchar(120),
    amount_money             bigint NOT NULL CHECK (amount_money > 0), -- minor units
    coins_granted            bigint NOT NULL DEFAULT 0,
    status                   varchar(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','SUCCESS','FAILED','REFUNDED')),
    idempotency_key          varchar(120) UNIQUE NOT NULL,
    raw_payload              jsonb,
    created_at               timestamptz NOT NULL DEFAULT now(),
    updated_at               timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT payments_provider_external UNIQUE (provider, external_id)
);
CREATE INDEX idx_payments_user ON payments(user_id, created_at DESC);

-- ---------- Admin audit ----------
CREATE TABLE audit_logs (
    id         bigserial PRIMARY KEY,
    admin_id   uuid NOT NULL REFERENCES users(id),
    action     varchar(80) NOT NULL,
    entity     varchar(60) NOT NULL,
    entity_id  varchar(100),
    details    jsonb,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_admin_time ON audit_logs(admin_id, created_at DESC);

-- ---------- Views ----------
CREATE VIEW v_popular_books AS
SELECT b.id, count(bv.id) AS views_7d
FROM books b
LEFT JOIN book_views bv ON bv.book_id = b.id AND bv.viewed_at > now() - interval '7 days'
WHERE b.is_published
GROUP BY b.id;

CREATE VIEW v_top_referrers AS
SELECT u.id AS referrer_id,
       u.public_id,
       u.full_name,
       count(rr.id) AS referral_count,
       coalesce(sum(rr.coins), 0) AS total_earned
FROM users u
LEFT JOIN referral_rewards rr ON rr.referrer_id = u.id
WHERE u.role = 'USER'
GROUP BY u.id, u.public_id, u.full_name;

CREATE VIEW v_trending_searches AS
SELECT lower(btrim(query)) AS query, count(*) AS cnt
FROM search_queries
WHERE created_at > now() - interval '7 days' AND char_length(btrim(query)) >= 2
GROUP BY lower(btrim(query));
