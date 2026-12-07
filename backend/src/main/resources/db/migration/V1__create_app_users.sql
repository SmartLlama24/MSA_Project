CREATE TABLE public.app_users (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    email text NOT NULL,
    password_hash text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT app_users_email_key UNIQUE (email),
    CONSTRAINT app_users_email_not_blank CHECK (length(trim(email)) > 0),
    CONSTRAINT app_users_password_hash_not_blank CHECK (length(trim(password_hash)) > 0)
);
