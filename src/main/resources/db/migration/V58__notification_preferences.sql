-- What each person wants to hear about. No row means both channels are on.

CREATE TABLE notification_preferences (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category VARCHAR(20) NOT NULL,
    in_app BOOLEAN NOT NULL,
    email BOOLEAN NOT NULL,
    CONSTRAINT notification_preferences_uq UNIQUE (user_id, category),
    CONSTRAINT notification_preferences_category_check
        CHECK (category IN ('ACADEMIC', 'ATTENDANCE', 'FINANCE', 'ANNOUNCEMENT', 'MESSAGE', 'GENERAL'))
);

-- Counting and clearing unread notifications.
CREATE INDEX idx_in_app_notifications_unread ON in_app_notifications (recipient_id) WHERE NOT read;
