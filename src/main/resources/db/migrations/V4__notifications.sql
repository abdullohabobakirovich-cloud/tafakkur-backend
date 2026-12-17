-- V4: yangi kitoblar uchun ilova ichidagi bildirishnomalar.

ALTER TABLE users ADD COLUMN new_book_notifications boolean NOT NULL DEFAULT true;

CREATE TABLE notifications (
    id         uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id    uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type       varchar(30) NOT NULL CHECK (type IN ('NEW_BOOK','SYSTEM')),
    title      varchar(200) NOT NULL,
    body       text,
    book_id    uuid REFERENCES books(id) ON DELETE SET NULL,
    data       jsonb NOT NULL DEFAULT '{}'::jsonb,
    is_read    boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_user_time ON notifications(user_id, created_at DESC);
CREATE INDEX idx_notifications_user_unread ON notifications(user_id, is_read) WHERE is_read = false;
