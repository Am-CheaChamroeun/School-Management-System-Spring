CREATE TABLE conversations (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id),
    guardian_id BIGINT NOT NULL REFERENCES guardians(id),
    teacher_id BIGINT NOT NULL REFERENCES teachers(id),
    subject VARCHAR(150) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    last_message_at TIMESTAMP NOT NULL,
    -- Each side's own "read up to here" marker - a message is unread for a
    -- participant if the other side sent it after their marker.
    guardian_last_read_at TIMESTAMP,
    teacher_last_read_at TIMESTAMP
);

CREATE TABLE messages (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conversation_id BIGINT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_role VARCHAR(20) NOT NULL,
    sender_user_id BIGINT NOT NULL REFERENCES users(id),
    body VARCHAR(2000) NOT NULL,
    sent_at TIMESTAMP NOT NULL
);

-- Every read of a conversation's messages filters by conversation and sorts by time.
CREATE INDEX idx_messages_conversation_sent_at ON messages (conversation_id, sent_at);
