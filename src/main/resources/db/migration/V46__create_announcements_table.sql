CREATE TABLE announcements (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    body VARCHAR(2000) NOT NULL,
    audience VARCHAR(20) NOT NULL,
    -- A class notice means nothing once its class is gone, so it goes with it.
    class_room_id BIGINT REFERENCES class_rooms(id) ON DELETE CASCADE,
    author_user_id BIGINT NOT NULL REFERENCES users(id),
    author_role VARCHAR(20) NOT NULL,
    pinned BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    CONSTRAINT announcements_class_room_check CHECK (
        (audience = 'CLASSROOM') = (class_room_id IS NOT NULL)
    )
);
