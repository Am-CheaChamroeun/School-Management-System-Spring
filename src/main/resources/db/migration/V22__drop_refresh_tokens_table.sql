-- Refresh tokens now live in Redis (see auth.RedisRefreshTokenStore), keyed
-- by token hash with a TTL, instead of a Postgres table checked by hand.
DROP TABLE refresh_tokens;
