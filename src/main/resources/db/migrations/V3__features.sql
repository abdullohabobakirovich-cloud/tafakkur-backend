-- V3: xatcho'p, fikr/baho, kitob testi, sertifikat va kunlik bonus.

-- ---------- Kunlik bonus ----------
ALTER TABLE users ADD COLUMN bonus_streak integer NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN last_bonus_date date;

INSERT INTO app_settings (key, value, description) VALUES
    ('daily_bonus_base_coins', '5'::jsonb, '1-kun uchun kunlik bonus tanga'),
    ('daily_bonus_step_coins', '5'::jsonb, 'Har keyingi kun uchun qo''shimcha tanga'),
    ('daily_bonus_max_day',    '10'::jsonb, 'Bonus ketma-ketligining maksimal kuni')
ON CONFLICT (key) DO NOTHING;

ALTER TABLE coin_transactions DROP CONSTRAINT IF EXISTS coin_transactions_type_check;
ALTER TABLE coin_transactions ADD CONSTRAINT coin_transactions_type_check
    CHECK (type IN ('SIGNUP_BONUS','REFERRAL_BONUS','PAYMENT_TOPUP','BOOK_PURCHASE',
                    'PREMIUM_PURCHASE','ADMIN_GIFT','REFUND','DAILY_LOGIN_BONUS'));

-- ---------- Baho/fikr agregati ----------
ALTER TABLE books ADD COLUMN rating_avg numeric(2,1) NOT NULL DEFAULT 0;
ALTER TABLE books ADD COLUMN rating_count integer NOT NULL DEFAULT 0;

-- ---------- Xatcho'p ----------
CREATE TABLE bookmarks (
    id          uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id     uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    book_id     uuid NOT NULL REFERENCES books(id) ON DELETE CASCADE,
    kind        varchar(10) NOT NULL CHECK (kind IN ('TEXT','AUDIO')),
    position_value bigint NOT NULL DEFAULT 0 CHECK (position_value >= 0),
    page_no     integer,
    note        text,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, book_id, kind)
);
CREATE INDEX idx_bookmarks_user_updated ON bookmarks(user_id, updated_at DESC);

-- ---------- Fikr va baho ----------
CREATE TABLE book_reviews (
    id          uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id     uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    book_id     uuid NOT NULL REFERENCES books(id) ON DELETE CASCADE,
    rating      integer NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment     text,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, book_id)
);
CREATE INDEX idx_book_reviews_book_time ON book_reviews(book_id, created_at DESC);

CREATE OR REPLACE FUNCTION update_book_rating() RETURNS trigger AS $$
DECLARE
    target uuid;
BEGIN
    target := CASE WHEN TG_OP = 'DELETE' THEN OLD.book_id ELSE NEW.book_id END;
    UPDATE books b
       SET rating_avg = COALESCE(
               (SELECT round(avg(r.rating)::numeric, 1) FROM book_reviews r WHERE r.book_id = target), 0),
           rating_count = (SELECT count(*) FROM book_reviews r WHERE r.book_id = target)
     WHERE b.id = target;
    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_book_reviews_rating ON book_reviews;
CREATE TRIGGER trg_book_reviews_rating
    AFTER INSERT OR UPDATE OR DELETE ON book_reviews
    FOR EACH ROW EXECUTE FUNCTION update_book_rating();

-- ---------- Kitobni tugatish ----------
CREATE TABLE book_completions (
    id           uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id      uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    book_id      uuid NOT NULL REFERENCES books(id) ON DELETE CASCADE,
    completed_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, book_id)
);

-- ---------- Test va sertifikat ----------
CREATE TABLE book_quizzes (
    id            uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    book_id       uuid NOT NULL UNIQUE REFERENCES books(id) ON DELETE CASCADE,
    title         varchar(200) NOT NULL DEFAULT 'Kitob testi',
    passing_score integer NOT NULL DEFAULT 100 CHECK (passing_score BETWEEN 1 AND 100),
    is_active     boolean NOT NULL DEFAULT true,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE quiz_questions (
    id            uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    quiz_id       uuid NOT NULL REFERENCES book_quizzes(id) ON DELETE CASCADE,
    prompt        text NOT NULL,
    options       jsonb NOT NULL CHECK (jsonb_typeof(options) = 'array'),
    correct_index integer NOT NULL CHECK (correct_index >= 0),
    explanation   text,
    position_no   integer NOT NULL DEFAULT 0,
    created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_quiz_questions_quiz ON quiz_questions(quiz_id, position_no);

CREATE TABLE quiz_attempts (
    id              uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    quiz_id         uuid NOT NULL REFERENCES book_quizzes(id) ON DELETE CASCADE,
    user_id         uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    answers         jsonb NOT NULL CHECK (jsonb_typeof(answers) = 'array'),
    score           integer NOT NULL CHECK (score BETWEEN 0 AND 100),
    correct_count   integer NOT NULL CHECK (correct_count >= 0),
    total_questions integer NOT NULL CHECK (total_questions > 0),
    passed          boolean NOT NULL,
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_quiz_attempts_user ON quiz_attempts(user_id, created_at DESC);

CREATE TABLE certificates (
    id             uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id        uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    book_id        uuid NOT NULL REFERENCES books(id) ON DELETE CASCADE,
    attempt_id     uuid REFERENCES quiz_attempts(id) ON DELETE SET NULL,
    certificate_no varchar(40) UNIQUE NOT NULL,
    full_name      varchar(150) NOT NULL,
    book_title     text NOT NULL,
    score          integer NOT NULL CHECK (score BETWEEN 0 AND 100),
    file_key       varchar(512) NOT NULL,
    created_at     timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, book_id)
);
CREATE INDEX idx_certificates_user ON certificates(user_id, created_at DESC);
