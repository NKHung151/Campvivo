-- Cài đặt chatbot do admin đổi lúc chạy (D-55). Đúng 1 dòng (id = 1).
CREATE TABLE chatbot_settings (
    id         SMALLINT    PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    enabled    BOOLEAN     NOT NULL DEFAULT TRUE,
    updated_by BIGINT      REFERENCES users (id) ON DELETE SET NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO chatbot_settings (id) VALUES (1);
