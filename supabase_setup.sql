-- ============================================================================
-- yteem ("Build Luxury Life") — Full Supabase Cloud Setup Script
-- Zero-Gmail Auth (Name + Mobile/Username + Password) + Postgres DB + RLS + HD Storage
-- ============================================================================
-- HOW TO RUN:
--   1. Open your Supabase Dashboard -> SQL Editor -> New Query
--   2. Paste this entire file and click RUN
--   3. Safe to re-run anytime (100% idempotent)
--
-- DEFAULT ADMIN LOGIN (editable anytime inside Admin Panel -> Settings):
--   Username : vivek
--   Password : 123456Vk
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA extensions;

-- ----------------------------------------------------------------------------
-- 1. CORE TABLES
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.yteem_settings (
    id text PRIMARY KEY,
    app_name text NOT NULL DEFAULT 'yteem',
    announcement text NOT NULL DEFAULT 'Welcome to yteem — Build Luxury Life! Stay active on tasks and creator outreach.',
    maintenance_mode boolean NOT NULL DEFAULT false,
    allow_registration boolean NOT NULL DEFAULT true,
    require_admin_approval boolean NOT NULL DEFAULT false,
    allow_posting boolean NOT NULL DEFAULT true,
    min_withdrawal_amount bigint NOT NULL DEFAULT 100 CHECK (min_withdrawal_amount >= 1),
    support_reply_target_hours bigint NOT NULL DEFAULT 2 CHECK (support_reply_target_hours >= 1),
    telegram_url text NOT NULL DEFAULT 'https://t.me/yteemofficial',
    terms_summary text NOT NULL DEFAULT 'All community posts, tasks, creator records, and payouts follow yteem moderation and verification rules.',
    privacy_summary text NOT NULL DEFAULT 'Your private profile, login credentials, direct support messages, wallet balance, and work history are strictly isolated.',
    updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.yteem_settings
    ADD COLUMN IF NOT EXISTS telegram_url text NOT NULL DEFAULT 'https://t.me/yteemofficial';

CREATE TABLE IF NOT EXISTS public.yteem_users (
    uid text PRIMARY KEY,
    member_code text NOT NULL UNIQUE,
    full_name text NOT NULL,
    username text NOT NULL,
    email text NOT NULL DEFAULT '',
    phone_number text,
    instagram_handle text,
    upi_id text,
    photo_url text,
    role text NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('ADMIN', 'MEMBER')),
    status text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'PENDING', 'BLOCKED')),
    can_post boolean NOT NULL DEFAULT true,
    total_creators bigint NOT NULL DEFAULT 0 CHECK (total_creators >= 0),
    total_completed_work bigint NOT NULL DEFAULT 0 CHECK (total_completed_work >= 0),
    devices jsonb NOT NULL DEFAULT '[]'::jsonb,
    notify_posts boolean NOT NULL DEFAULT true,
    notify_work boolean NOT NULL DEFAULT true,
    notify_wallet boolean NOT NULL DEFAULT true,
    joined_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- Private credentials tables (RLS enabled with ZERO client policies — RPC-only!)
CREATE TABLE IF NOT EXISTS public.yteem_user_secrets (
    uid text PRIMARY KEY REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    phone_number text NOT NULL UNIQUE,
    password_hash text NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_admin_credentials (
    id text PRIMARY KEY,
    admin_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    admin_identifier text NOT NULL UNIQUE,
    password_hash text NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_sessions (
    token text PRIMARY KEY,
    uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    portal_mode text NOT NULL CHECK (portal_mode IN ('USER', 'ADMIN')),
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL DEFAULT (now() + interval '90 days')
);

CREATE TABLE IF NOT EXISTS public.yteem_admin_notes (
    user_id text PRIMARY KEY REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    note text NOT NULL DEFAULT '',
    updated_by_uid text NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_posts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    author_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    author_name text NOT NULL,
    author_member_code text NOT NULL,
    author_photo_url text,
    text text NOT NULL DEFAULT '',
    image_urls jsonb NOT NULL DEFAULT '[]'::jsonb,
    pinned boolean NOT NULL DEFAULT false,
    like_count bigint NOT NULL DEFAULT 0 CHECK (like_count >= 0),
    comment_count bigint NOT NULL DEFAULT 0 CHECK (comment_count >= 0),
    report_count bigint NOT NULL DEFAULT 0 CHECK (report_count >= 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_post_likes (
    post_id uuid NOT NULL REFERENCES public.yteem_posts(id) ON DELETE CASCADE,
    user_id text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_name text NOT NULL DEFAULT 'Member',
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (post_id, user_id)
);

CREATE TABLE IF NOT EXISTS public.yteem_post_comments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    post_id uuid NOT NULL REFERENCES public.yteem_posts(id) ON DELETE CASCADE,
    author_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    author_name text NOT NULL,
    author_member_code text NOT NULL,
    text text NOT NULL,
    parent_comment_id text,
    reply_to_name text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_saved_posts (
    user_id text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    post_id uuid NOT NULL REFERENCES public.yteem_posts(id) ON DELETE CASCADE,
    saved_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, post_id)
);

CREATE TABLE IF NOT EXISTS public.yteem_post_reports (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    post_id uuid NOT NULL,
    post_author_uid text NOT NULL,
    post_snippet text,
    reporter_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    reporter_name text NOT NULL,
    reason text NOT NULL,
    status text NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'REVIEWED', 'DISMISSED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_conversations (
    member_uid text PRIMARY KEY REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_code text NOT NULL,
    member_name text NOT NULL,
    member_photo_url text,
    last_message text NOT NULL DEFAULT '',
    last_sender_role text NOT NULL DEFAULT 'MEMBER',
    unread_by_admin bigint NOT NULL DEFAULT 0 CHECK (unread_by_admin >= 0),
    unread_by_member bigint NOT NULL DEFAULT 0 CHECK (unread_by_member >= 0),
    pinned boolean NOT NULL DEFAULT false,
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_messages (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    member_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    sender_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    sender_name text NOT NULL,
    sender_role text NOT NULL DEFAULT 'MEMBER',
    text text NOT NULL DEFAULT '',
    attachment_type text NOT NULL DEFAULT 'NONE',
    attachment_name text,
    attachment_data text,
    reply_to_id text,
    reply_to_snippet text,
    seen boolean NOT NULL DEFAULT false,
    pinned boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_tasks (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    task_code text NOT NULL,
    title text NOT NULL,
    instructions text NOT NULL DEFAULT '',
    assigned_by_uid text NOT NULL,
    assigned_by_name text NOT NULL DEFAULT 'yteem Team',
    assigned_to_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    assigned_to_code text NOT NULL,
    assigned_to_name text NOT NULL,
    priority text NOT NULL DEFAULT 'MEDIUM',
    status text NOT NULL DEFAULT 'PENDING',
    deadline_at timestamptz,
    attachment_data text,
    submission_text text,
    submission_proofs jsonb NOT NULL DEFAULT '[]'::jsonb,
    submitted_at timestamptz,
    admin_remarks text,
    rejection_reason text,
    is_draft boolean NOT NULL DEFAULT false,
    is_saved boolean NOT NULL DEFAULT false,
    is_important boolean NOT NULL DEFAULT false,
    reward_amount bigint NOT NULL DEFAULT 0 CHECK (reward_amount >= 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_task_comments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id uuid NOT NULL REFERENCES public.yteem_tasks(id) ON DELETE CASCADE,
    assigned_to_uid text NOT NULL,
    author_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    author_name text NOT NULL,
    text text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_creators (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_code text NOT NULL,
    creator_name text NOT NULL,
    channel_name text NOT NULL,
    channel_link text NOT NULL,
    category text NOT NULL DEFAULT 'General',
    assigned_to_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    assigned_to_code text NOT NULL,
    contact_status text NOT NULL DEFAULT 'PENDING',
    notes text NOT NULL DEFAULT '',
    proof_image text,
    verified_by_admin boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_targets (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    member_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_code text NOT NULL,
    title text NOT NULL,
    period_type text NOT NULL DEFAULT 'DAILY',
    scope_type text NOT NULL DEFAULT 'INDIVIDUAL',
    target_value bigint NOT NULL DEFAULT 10 CHECK (target_value >= 1),
    achieved_value bigint NOT NULL DEFAULT 0 CHECK (achieved_value >= 0),
    bonus_amount bigint NOT NULL DEFAULT 0 CHECK (bonus_amount >= 0),
    status text NOT NULL DEFAULT 'ACTIVE',
    deadline_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_personal_notes (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    title text NOT NULL,
    content text NOT NULL DEFAULT '',
    checklist_done boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_wallets (
    member_uid text PRIMARY KEY REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_code text NOT NULL,
    available_balance bigint NOT NULL DEFAULT 0 CHECK (available_balance >= 0),
    total_earning bigint NOT NULL DEFAULT 0 CHECK (total_earning >= 0),
    total_withdrawn bigint NOT NULL DEFAULT 0 CHECK (total_withdrawn >= 0),
    pending_withdrawal bigint NOT NULL DEFAULT 0 CHECK (pending_withdrawal >= 0),
    bonus_received bigint NOT NULL DEFAULT 0 CHECK (bonus_received >= 0),
    referral_commission bigint NOT NULL DEFAULT 0 CHECK (referral_commission >= 0),
    story_earning bigint NOT NULL DEFAULT 0 CHECK (story_earning >= 0),
    penalty_deduction bigint NOT NULL DEFAULT 0 CHECK (penalty_deduction >= 0),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_transactions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tx_code text NOT NULL,
    member_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_code text NOT NULL,
    amount bigint NOT NULL CHECK (amount > 0),
    direction text NOT NULL CHECK (direction IN ('CREDIT', 'DEBIT')),
    reason_category text NOT NULL DEFAULT 'OTHER',
    reason_note text NOT NULL DEFAULT '',
    previous_balance bigint NOT NULL DEFAULT 0,
    new_balance bigint NOT NULL DEFAULT 0,
    admin_uid text NOT NULL DEFAULT '',
    status text NOT NULL DEFAULT 'COMPLETED' CHECK (status IN ('COMPLETED', 'REVERSED')),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_withdrawals (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_code text NOT NULL,
    member_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_code text NOT NULL,
    member_name text NOT NULL,
    amount bigint NOT NULL CHECK (amount > 0),
    payout_method text NOT NULL DEFAULT 'UPI' CHECK (payout_method IN ('UPI', 'BANK')),
    upi_id text NOT NULL DEFAULT '',
    bank_account_holder text NOT NULL DEFAULT '',
    bank_account_number text NOT NULL DEFAULT '',
    bank_ifsc_code text NOT NULL DEFAULT '',
    status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'PROCESSING', 'PAID', 'REJECTED')),
    payment_proof_image text,
    payment_ref_id text,
    admin_remarks text,
    paid_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- Idempotent upgrade for existing installations
ALTER TABLE public.yteem_withdrawals ADD COLUMN IF NOT EXISTS payout_method text NOT NULL DEFAULT 'UPI';
ALTER TABLE public.yteem_withdrawals ADD COLUMN IF NOT EXISTS bank_account_holder text NOT NULL DEFAULT '';
ALTER TABLE public.yteem_withdrawals ADD COLUMN IF NOT EXISTS bank_account_number text NOT NULL DEFAULT '';
ALTER TABLE public.yteem_withdrawals ADD COLUMN IF NOT EXISTS bank_ifsc_code text NOT NULL DEFAULT '';

CREATE TABLE IF NOT EXISTS public.yteem_notifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    member_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    type text NOT NULL DEFAULT 'ANNOUNCEMENT',
    title text NOT NULL,
    body text NOT NULL DEFAULT '',
    ref_id text,
    read boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_support_tickets (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_code text NOT NULL,
    member_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_code text NOT NULL,
    member_name text NOT NULL,
    category text NOT NULL,
    description text NOT NULL,
    screenshot_image text,
    status text NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'PENDING', 'RESOLVED')),
    admin_reply text,
    feedback_rating bigint NOT NULL DEFAULT 0 CHECK (feedback_rating BETWEEN 0 AND 5),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_announcements (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    title text NOT NULL,
    message text NOT NULL,
    priority text NOT NULL DEFAULT 'NORMAL',
    admin_uid text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_audit_logs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_uid text NOT NULL,
    actor_name text NOT NULL,
    action text NOT NULL,
    target_type text NOT NULL,
    target_id text NOT NULL,
    details text NOT NULL DEFAULT '',
    created_at timestamptz NOT NULL DEFAULT now()
);

-- Helpful Indexes
CREATE INDEX IF NOT EXISTS idx_yteem_posts_created ON public.yteem_posts (pinned DESC, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_yteem_messages_member ON public.yteem_messages (member_uid, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_yteem_tasks_assignee ON public.yteem_tasks (assigned_to_uid, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_yteem_creators_assignee ON public.yteem_creators (assigned_to_uid, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_yteem_tx_member ON public.yteem_transactions (member_uid, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_yteem_wd_member ON public.yteem_withdrawals (member_uid, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_yteem_notif_member ON public.yteem_notifications (member_uid, created_at DESC);

-- ----------------------------------------------------------------------------
-- 2. DEFAULT SEED DATA (Idempotent — never overwrites custom Admin changes)
-- ----------------------------------------------------------------------------

INSERT INTO public.yteem_settings (id)
VALUES ('global')
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.yteem_users (uid, member_code, full_name, username, role, status, can_post)
VALUES ('admin_owner_001', 'YT0001', 'yteem Owner', 'yteem_owner', 'ADMIN', 'ACTIVE', true)
ON CONFLICT (uid) DO NOTHING;

INSERT INTO public.yteem_wallets (member_uid, member_code)
VALUES ('admin_owner_001', 'YT0001')
ON CONFLICT (member_uid) DO NOTHING;

INSERT INTO public.yteem_admin_credentials (id, admin_uid, admin_identifier, password_hash)
VALUES (
    'primary',
    'admin_owner_001',
    'vivek',
    extensions.crypt('123456Vk', extensions.gen_salt('bf'))
)
ON CONFLICT (id) DO NOTHING;

-- ----------------------------------------------------------------------------
-- 3. SESSION HELPER FUNCTIONS (Read x-yteem-session header securely)
-- ----------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.yteem_session_token()
RETURNS text
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_headers text;
    v_token text;
BEGIN
    v_headers := current_setting('request.headers', true);
    IF v_headers IS NULL OR v_headers = '' THEN
        RETURN NULL;
    END IF;
    v_token := nullif(trim(coalesce(v_headers::json ->> 'x-yteem-session', '')), '');
    RETURN v_token;
EXCEPTION WHEN OTHERS THEN
    RETURN NULL;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_session_uid()
RETURNS text
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, extensions
AS $$
    SELECT s.uid
    FROM public.yteem_sessions s
    WHERE s.token = public.yteem_session_token()
      AND s.expires_at > now()
    LIMIT 1;
$$;

CREATE OR REPLACE FUNCTION public.yteem_session_is_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, extensions
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.yteem_sessions s
        JOIN public.yteem_users u ON u.uid = s.uid
        WHERE s.token = public.yteem_session_token()
          AND s.expires_at > now()
          AND s.portal_mode = 'ADMIN'
          AND u.role = 'ADMIN'
    );
$$;

CREATE OR REPLACE FUNCTION public.yteem_session_is_active()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, extensions
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.yteem_users u
        WHERE u.uid = public.yteem_session_uid()
          AND (u.status = 'ACTIVE' OR u.role = 'ADMIN')
    );
$$;

-- Protect sensitive columns on yteem_users from non-admin self-updates
CREATE OR REPLACE FUNCTION public.yteem_guard_user_update()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        NEW.role := OLD.role;
        NEW.status := OLD.status;
        NEW.can_post := OLD.can_post;
        NEW.member_code := OLD.member_code;
        NEW.total_creators := OLD.total_creators;
        NEW.total_completed_work := OLD.total_completed_work;
        NEW.verified_followers := OLD.verified_followers;
        NEW.followers_verified := OLD.followers_verified;
        NEW.referred_by_code := OLD.referred_by_code;
        NEW.referral_count := OLD.referral_count;
    END IF;
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_yteem_guard_user_update ON public.yteem_users;
CREATE TRIGGER trg_yteem_guard_user_update
    BEFORE UPDATE ON public.yteem_users
    FOR EACH ROW
    EXECUTE FUNCTION public.yteem_guard_user_update();

CREATE OR REPLACE FUNCTION public.yteem_guard_task_update()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        IF NEW.status IN ('APPROVED', 'REJECTED', 'CANCELLED') AND NEW.status <> OLD.status THEN
            RAISE EXCEPTION 'Only admin can approve, reject, or cancel tasks.';
        END IF;
        NEW.reward_amount := OLD.reward_amount;
        NEW.assigned_to_uid := OLD.assigned_to_uid;
        NEW.assigned_to_code := OLD.assigned_to_code;
        NEW.assigned_by_uid := OLD.assigned_by_uid;
        NEW.admin_remarks := OLD.admin_remarks;
        NEW.rejection_reason := OLD.rejection_reason;
    END IF;
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_yteem_guard_task_update ON public.yteem_tasks;
CREATE TRIGGER trg_yteem_guard_task_update
    BEFORE UPDATE ON public.yteem_tasks
    FOR EACH ROW
    EXECUTE FUNCTION public.yteem_guard_task_update();

CREATE OR REPLACE FUNCTION public.yteem_guard_creator_update()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        NEW.verified_by_admin := OLD.verified_by_admin;
        NEW.assigned_to_uid := OLD.assigned_to_uid;
    END IF;
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_yteem_guard_creator_update ON public.yteem_creators;
CREATE TRIGGER trg_yteem_guard_creator_update
    BEFORE UPDATE ON public.yteem_creators
    FOR EACH ROW
    EXECUTE FUNCTION public.yteem_guard_creator_update();

CREATE OR REPLACE FUNCTION public.yteem_guard_post_update()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        NEW.pinned := OLD.pinned;
        NEW.author_uid := OLD.author_uid;
    END IF;
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_yteem_guard_post_update ON public.yteem_posts;
CREATE TRIGGER trg_yteem_guard_post_update
    BEFORE UPDATE ON public.yteem_posts
    FOR EACH ROW
    EXECUTE FUNCTION public.yteem_guard_post_update();

-- ----------------------------------------------------------------------------
-- 4. AUTH & ATOMIC BUSINESS RPCs (SECURITY DEFINER)
-- ----------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.yteem_register(
    p_full_name text,
    p_phone text,
    p_password text,
    p_device_label text DEFAULT 'Android Device'
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_allow_reg boolean;
    v_req_approval boolean;
    v_name text;
    v_phone text;
    v_username text;
    v_uid text;
    v_code text;
    v_status text;
    v_token text;
    v_device text;
BEGIN
    SELECT allow_registration, require_admin_approval
    INTO v_allow_reg, v_req_approval
    FROM public.yteem_settings
    WHERE id = 'global';

    IF coalesce(v_allow_reg, true) = false THEN
        RAISE EXCEPTION 'New registrations are temporarily paused.';
    END IF;

    v_name := left(trim(coalesce(p_full_name, '')), 80);
    v_phone := regexp_replace(coalesce(p_phone, ''), '[^0-9+]', '', 'g');
    IF length(v_name) < 2 THEN
        RAISE EXCEPTION 'Full name must be at least 2 characters.';
    END IF;
    IF length(v_phone) < 7 OR length(v_phone) > 20 THEN
        RAISE EXCEPTION 'Enter a valid mobile number.';
    END IF;
    IF length(coalesce(p_password, '')) < 6 THEN
        RAISE EXCEPTION 'Password must be at least 6 characters.';
    END IF;

    IF EXISTS (SELECT 1 FROM public.yteem_user_secrets WHERE phone_number = v_phone) THEN
        RAISE EXCEPTION 'This mobile number is already registered. Please Login instead.';
    END IF;
    IF EXISTS (SELECT 1 FROM public.yteem_admin_credentials WHERE lower(admin_identifier) = lower(v_phone)) THEN
        RAISE EXCEPTION 'This mobile number cannot be registered. Please use another number.';
    END IF;

    v_uid := 'u_' || replace(gen_random_uuid()::text, '-', '');
    v_code := 'YT' || lpad(((1001 + (abs(hashtext(v_uid)) % 8998))::text), 4, '0');
    WHILE EXISTS (SELECT 1 FROM public.yteem_users WHERE member_code = v_code) LOOP
        v_code := 'YT' || lpad(((1001 + floor(random() * 8998)::int)::text), 4, '0');
    END LOOP;

    v_username := left(
        coalesce(nullif(regexp_replace(lower(v_name), '[^a-z0-9]', '', 'g'), ''), 'member'),
        14
    ) || '_' || right(regexp_replace(v_phone, '[^0-9]', '', 'g'), 4);

    v_status := CASE WHEN coalesce(v_req_approval, false) THEN 'PENDING' ELSE 'ACTIVE' END;
    v_device := left(coalesce(nullif(trim(p_device_label), ''), 'Android Device'), 80);

    INSERT INTO public.yteem_users (
        uid, member_code, full_name, username, phone_number,
        role, status, can_post, devices
    ) VALUES (
        v_uid, v_code, v_name, v_username, v_phone,
        'MEMBER', v_status, true, jsonb_build_array(v_device)
    );

    INSERT INTO public.yteem_user_secrets (uid, phone_number, password_hash)
    VALUES (v_uid, v_phone, extensions.crypt(p_password, extensions.gen_salt('bf')));

    INSERT INTO public.yteem_wallets (member_uid, member_code)
    VALUES (v_uid, v_code);

    v_token := encode(extensions.gen_random_bytes(32), 'hex');
    INSERT INTO public.yteem_sessions (token, uid, portal_mode)
    VALUES (v_token, v_uid, 'USER');

    RETURN jsonb_build_object(
        'token', v_token,
        'uid', v_uid,
        'portal_mode', 'USER',
        'member_code', v_code,
        'admin_identifier', ''
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_login(
    p_identifier text,
    p_password text,
    p_device_label text DEFAULT 'Android Device'
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_clean_id text;
    v_clean_phone text;
    v_admin record;
    v_member record;
    v_token text;
    v_device text;
    v_devices jsonb;
BEGIN
    v_clean_id := lower(trim(coalesce(p_identifier, '')));
    v_clean_phone := regexp_replace(coalesce(p_identifier, ''), '[^0-9+]', '', 'g');
    v_device := left(coalesce(nullif(trim(p_device_label), ''), 'Android Device'), 80);

    IF length(v_clean_id) < 3 OR length(coalesce(p_password, '')) = 0 THEN
        RAISE EXCEPTION 'Enter your username/mobile number and password.';
    END IF;

    -- 1. Check dedicated Admin portal credentials first
    SELECT ac.admin_uid, ac.admin_identifier, ac.password_hash
    INTO v_admin
    FROM public.yteem_admin_credentials ac
    WHERE lower(ac.admin_identifier) = v_clean_id
       OR (length(v_clean_phone) >= 7 AND ac.admin_identifier = v_clean_phone)
    LIMIT 1;

    IF FOUND AND v_admin.password_hash = extensions.crypt(p_password, v_admin.password_hash) THEN
        v_token := encode(extensions.gen_random_bytes(32), 'hex');
        INSERT INTO public.yteem_sessions (token, uid, portal_mode)
        VALUES (v_token, v_admin.admin_uid, 'ADMIN');

        RETURN jsonb_build_object(
            'token', v_token,
            'uid', v_admin.admin_uid,
            'portal_mode', 'ADMIN',
            'admin_identifier', v_admin.admin_identifier
        );
    END IF;

    -- 2. Check regular member credentials (phone, username, or member code)
    SELECT u.uid, u.devices, s.password_hash
    INTO v_member
    FROM public.yteem_user_secrets s
    JOIN public.yteem_users u ON u.uid = s.uid
    WHERE (length(v_clean_phone) >= 7 AND (
               s.phone_number = v_clean_phone
               OR right(regexp_replace(s.phone_number, '[^0-9]', '', 'g'), 10) = right(regexp_replace(v_clean_phone, '[^0-9]', '', 'g'), 10)
          ))
       OR lower(u.username) = v_clean_id
       OR lower(u.member_code) = v_clean_id
    LIMIT 1;

    IF NOT FOUND OR v_member.password_hash <> extensions.crypt(p_password, v_member.password_hash) THEN
        RAISE EXCEPTION 'Invalid username/mobile number or password.';
    END IF;

    -- Record device label (keep up to 10 unique)
    v_devices := coalesce(v_member.devices, '[]'::jsonb);
    IF NOT (v_devices ? v_device) THEN
        UPDATE public.yteem_users
        SET devices = (
            SELECT coalesce(jsonb_agg(val), '[]'::jsonb)
            FROM (
                SELECT val FROM jsonb_array_elements_text(jsonb_build_array(v_device) || v_devices) AS val
                LIMIT 10
            ) sub
        ),
        updated_at = now()
        WHERE uid = v_member.uid;
    END IF;

    v_token := encode(extensions.gen_random_bytes(32), 'hex');
    INSERT INTO public.yteem_sessions (token, uid, portal_mode)
    VALUES (v_token, v_member.uid, 'USER');

    RETURN jsonb_build_object(
        'token', v_token,
        'uid', v_member.uid,
        'portal_mode', 'USER',
        'admin_identifier', ''
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_logout(p_token text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
BEGIN
    DELETE FROM public.yteem_sessions WHERE token = p_token;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_validate_session(p_token text)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_sess record;
    v_admin_id text := '';
BEGIN
    SELECT s.uid, s.portal_mode
    INTO v_sess
    FROM public.yteem_sessions s
    JOIN public.yteem_users u ON u.uid = s.uid
    WHERE s.token = p_token
      AND s.expires_at > now()
    LIMIT 1;

    IF NOT FOUND THEN
        RETURN jsonb_build_object('valid', false);
    END IF;

    IF v_sess.portal_mode = 'ADMIN' THEN
        SELECT admin_identifier INTO v_admin_id
        FROM public.yteem_admin_credentials
        WHERE admin_uid = v_sess.uid
        LIMIT 1;
    END IF;

    RETURN jsonb_build_object(
        'valid', true,
        'uid', v_sess.uid,
        'portal_mode', v_sess.portal_mode,
        'admin_identifier', coalesce(v_admin_id, '')
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_update_admin_credentials(
    p_new_identifier text,
    p_new_password text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_clean_id text;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required.';
    END IF;
    v_uid := public.yteem_session_uid();
    v_clean_id := lower(trim(coalesce(p_new_identifier, '')));
    IF length(v_clean_id) < 3 OR length(v_clean_id) > 60 THEN
        RAISE EXCEPTION 'Admin username/mobile must be 3 to 60 characters.';
    END IF;
    IF length(coalesce(p_new_password, '')) < 6 THEN
        RAISE EXCEPTION 'Admin password must be at least 6 characters.';
    END IF;
    IF EXISTS (SELECT 1 FROM public.yteem_user_secrets WHERE lower(phone_number) = v_clean_id) THEN
        RAISE EXCEPTION 'Admin identifier cannot match a member mobile number.';
    END IF;

    UPDATE public.yteem_admin_credentials
    SET admin_identifier = v_clean_id,
        password_hash = extensions.crypt(p_new_password, extensions.gen_salt('bf')),
        updated_at = now()
    WHERE admin_uid = v_uid;

    IF NOT FOUND THEN
        INSERT INTO public.yteem_admin_credentials (id, admin_uid, admin_identifier, password_hash)
        VALUES ('primary', v_uid, v_clean_id, extensions.crypt(p_new_password, extensions.gen_salt('bf')))
        ON CONFLICT (id) DO UPDATE
        SET admin_identifier = EXCLUDED.admin_identifier,
            password_hash = EXCLUDED.password_hash,
            updated_at = now();
    END IF;

    RETURN jsonb_build_object('admin_identifier', v_clean_id);
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_toggle_like(
    p_post_id uuid,
    p_currently_liked boolean
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_user record;
    v_post record;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_uid := public.yteem_session_uid();
    SELECT full_name INTO v_user FROM public.yteem_users WHERE uid = v_uid;
    SELECT id, author_uid, text INTO v_post FROM public.yteem_posts WHERE id = p_post_id FOR UPDATE;
    IF NOT FOUND THEN RETURN; END IF;

    IF p_currently_liked THEN
        DELETE FROM public.yteem_post_likes WHERE post_id = p_post_id AND user_id = v_uid;
        IF FOUND THEN
            UPDATE public.yteem_posts
            SET like_count = GREATEST(0, like_count - 1), updated_at = now()
            WHERE id = p_post_id;
        END IF;
    ELSE
        INSERT INTO public.yteem_post_likes (post_id, user_id, member_name)
        VALUES (p_post_id, v_uid, coalesce(nullif(v_user.full_name, ''), 'Member'))
        ON CONFLICT (post_id, user_id) DO NOTHING;

        IF FOUND THEN
            UPDATE public.yteem_posts
            SET like_count = like_count + 1, updated_at = now()
            WHERE id = p_post_id;

            IF v_post.author_uid <> v_uid THEN
                INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id)
                VALUES (
                    v_post.author_uid,
                    'NEW_LIKE',
                    left(v_user.full_name || ' liked your post', 120),
                    left(coalesce(nullif(v_post.text, ''), 'Liked your photo post'), 120),
                    p_post_id::text
                );
            END IF;
        END IF;
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_add_comment(
    p_post_id uuid,
    p_text text,
    p_parent_comment_id text DEFAULT NULL,
    p_reply_to_name text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_user record;
    v_post record;
    v_clean text;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_clean := left(trim(coalesce(p_text, '')), 1000);
    IF length(v_clean) = 0 THEN
        RAISE EXCEPTION 'Comment cannot be empty.';
    END IF;
    v_uid := public.yteem_session_uid();
    SELECT full_name, member_code INTO v_user FROM public.yteem_users WHERE uid = v_uid;
    SELECT id, author_uid INTO v_post FROM public.yteem_posts WHERE id = p_post_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Post not found.';
    END IF;

    INSERT INTO public.yteem_post_comments (
        post_id, author_uid, author_name, author_member_code, text, parent_comment_id, reply_to_name
    ) VALUES (
        p_post_id, v_uid, v_user.full_name, v_user.member_code, v_clean, p_parent_comment_id, p_reply_to_name
    );

    UPDATE public.yteem_posts
    SET comment_count = comment_count + 1, updated_at = now()
    WHERE id = p_post_id;

    IF v_post.author_uid <> v_uid THEN
        INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id)
        VALUES (
            v_post.author_uid,
            CASE WHEN p_parent_comment_id IS NOT NULL THEN 'COMMENT_REPLY' ELSE 'NEW_COMMENT' END,
            left(v_user.full_name || ' commented on your post', 120),
            left(v_clean, 140),
            p_post_id::text
        );
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_delete_comment(
    p_post_id uuid,
    p_comment_id uuid
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_author text;
BEGIN
    v_uid := public.yteem_session_uid();
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Sign in required.';
    END IF;
    SELECT author_uid INTO v_author FROM public.yteem_post_comments WHERE id = p_comment_id AND post_id = p_post_id;
    IF NOT FOUND THEN RETURN; END IF;
    IF v_author <> v_uid AND NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Not authorized to delete this comment.';
    END IF;

    DELETE FROM public.yteem_post_comments WHERE id = p_comment_id;
    UPDATE public.yteem_posts
    SET comment_count = GREATEST(0, comment_count - 1), updated_at = now()
    WHERE id = p_post_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_report_post(
    p_post_id uuid,
    p_reason text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_user record;
    v_post record;
    v_reason text;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_reason := left(trim(coalesce(p_reason, '')), 500);
    IF length(v_reason) < 2 THEN
        RAISE EXCEPTION 'Please provide a reason for reporting.';
    END IF;
    v_uid := public.yteem_session_uid();
    SELECT full_name INTO v_user FROM public.yteem_users WHERE uid = v_uid;
    SELECT id, author_uid, text INTO v_post FROM public.yteem_posts WHERE id = p_post_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Post not found.';
    END IF;

    INSERT INTO public.yteem_post_reports (
        post_id, post_author_uid, post_snippet, reporter_uid, reporter_name, reason, status
    ) VALUES (
        p_post_id, v_post.author_uid, left(v_post.text, 250), v_uid, v_user.full_name, v_reason, 'OPEN'
    );

    UPDATE public.yteem_posts
    SET report_count = report_count + 1, updated_at = now()
    WHERE id = p_post_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_add_creator(
    p_creator_name text,
    p_channel_name text,
    p_channel_link text,
    p_category text,
    p_notes text,
    p_proof_image text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_user record;
    v_code text;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_uid := public.yteem_session_uid();
    SELECT uid, member_code INTO v_user FROM public.yteem_users WHERE uid = v_uid;

    IF EXISTS (
        SELECT 1 FROM public.yteem_creators
        WHERE assigned_to_uid = v_uid
          AND (lower(channel_link) = lower(trim(p_channel_link)) OR lower(channel_name) = lower(trim(p_channel_name)))
    ) THEN
        RAISE EXCEPTION 'Duplicate entry: this channel is already registered.';
    END IF;

    v_code := 'CR' || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');
    INSERT INTO public.yteem_creators (
        creator_code, creator_name, channel_name, channel_link, category,
        assigned_to_uid, assigned_to_code, contact_status, notes, proof_image
    ) VALUES (
        v_code, left(trim(p_creator_name), 100), left(trim(p_channel_name), 120),
        left(trim(p_channel_link), 300), left(coalesce(nullif(trim(p_category), ''), 'General'), 60),
        v_user.uid, v_user.member_code, 'PENDING', left(trim(coalesce(p_notes, '')), 2000), p_proof_image
    );

    UPDATE public.yteem_users
    SET total_creators = total_creators + 1, updated_at = now()
    WHERE uid = v_uid;
END;
$$;

DROP FUNCTION IF EXISTS public.yteem_request_withdrawal(bigint);

CREATE OR REPLACE FUNCTION public.yteem_request_withdrawal(
    p_amount bigint,
    p_payout_method text DEFAULT 'UPI',
    p_upi_id text DEFAULT '',
    p_bank_account_holder text DEFAULT '',
    p_bank_account_number text DEFAULT '',
    p_bank_ifsc_code text DEFAULT ''
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_min_wd bigint;
    v_wallet record;
    v_user record;
    v_code text;
    v_method text;
    v_upi text;
    v_holder text;
    v_acc_no text;
    v_ifsc text;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_uid := public.yteem_session_uid();
    SELECT min_withdrawal_amount INTO v_min_wd FROM public.yteem_settings WHERE id = 'global';
    v_min_wd := coalesce(v_min_wd, 100);

    IF p_amount < v_min_wd THEN
        RAISE EXCEPTION 'Minimum withdrawal amount is ₹%', v_min_wd;
    END IF;
    IF p_amount > 1000000 THEN
        RAISE EXCEPTION 'Maximum single withdrawal is ₹10,00,000';
    END IF;

    v_method := upper(trim(coalesce(p_payout_method, 'UPI')));
    IF v_method NOT IN ('UPI', 'BANK') THEN
        RAISE EXCEPTION 'Choose UPI or Bank Account for withdrawal.';
    END IF;

    v_upi := lower(trim(coalesce(p_upi_id, '')));
    v_holder := left(trim(coalesce(p_bank_account_holder, '')), 120);
    v_acc_no := regexp_replace(coalesce(p_bank_account_number, ''), '[^0-9]', '', 'g');
    v_ifsc := upper(regexp_replace(coalesce(p_bank_ifsc_code, ''), '[^A-Za-z0-9]', '', 'g'));

    IF v_method = 'UPI' THEN
        IF v_upi !~ '^[a-z0-9._-]{2,}@[a-z0-9.-]{2,}$' THEN
            RAISE EXCEPTION 'Please enter a valid UPI ID (e.g. name@upi).';
        END IF;
        v_holder := '';
        v_acc_no := '';
        v_ifsc := '';
    ELSE
        IF length(v_holder) < 2 THEN
            RAISE EXCEPTION 'Please enter account holder name.';
        END IF;
        IF v_acc_no !~ '^[0-9]{9,18}$' THEN
            RAISE EXCEPTION 'Please enter a valid 9-18 digit bank account number.';
        END IF;
        IF v_ifsc !~ '^[A-Z]{4}0[A-Z0-9]{6}$' THEN
            RAISE EXCEPTION 'Please enter a valid 11-character IFSC code.';
        END IF;
        v_upi := '';
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.yteem_withdrawals
        WHERE member_uid = v_uid AND status IN ('PENDING', 'APPROVED', 'PROCESSING')
    ) THEN
        RAISE EXCEPTION 'You already have an active withdrawal request in progress.';
    END IF;

    SELECT * INTO v_wallet FROM public.yteem_wallets WHERE member_uid = v_uid FOR UPDATE;
    IF NOT FOUND OR v_wallet.available_balance < p_amount THEN
        RAISE EXCEPTION 'Insufficient available balance.';
    END IF;
    SELECT member_code, full_name INTO v_user FROM public.yteem_users WHERE uid = v_uid;

    IF v_method = 'UPI' THEN
        UPDATE public.yteem_users
        SET upi_id = v_upi, updated_at = now()
        WHERE uid = v_uid;
    END IF;

    UPDATE public.yteem_wallets
    SET available_balance = available_balance - p_amount,
        pending_withdrawal = pending_withdrawal + p_amount,
        updated_at = now()
    WHERE member_uid = v_uid;

    v_code := 'WD' || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');
    INSERT INTO public.yteem_withdrawals (
        request_code, member_uid, member_code, member_name, amount,
        payout_method, upi_id, bank_account_holder, bank_account_number, bank_ifsc_code, status
    ) VALUES (
        v_code, v_uid, v_user.member_code, v_user.full_name, p_amount,
        v_method, v_upi, v_holder, v_acc_no, v_ifsc, 'PENDING'
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_adjust_wallet(
    p_target_uid text,
    p_amount bigint,
    p_direction text,
    p_category text,
    p_note text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_actor_uid text;
    v_actor_name text;
    v_wallet record;
    v_user record;
    v_prev bigint;
    v_new bigint;
    v_tx_id uuid;
    v_tx_code text;
    v_clean_note text;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required.';
    END IF;
    IF p_amount < 1 OR p_amount > 10000000 THEN
        RAISE EXCEPTION 'Amount must be between ₹1 and ₹1,00,00,000.';
    END IF;
    IF p_direction NOT IN ('CREDIT', 'DEBIT') THEN
        RAISE EXCEPTION 'Invalid direction.';
    END IF;

    v_actor_uid := public.yteem_session_uid();
    SELECT full_name INTO v_actor_name FROM public.yteem_users WHERE uid = v_actor_uid;
    SELECT uid, member_code INTO v_user FROM public.yteem_users WHERE uid = p_target_uid;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target member not found.';
    END IF;

    INSERT INTO public.yteem_wallets (member_uid, member_code)
    VALUES (v_user.uid, v_user.member_code)
    ON CONFLICT (member_uid) DO NOTHING;

    SELECT * INTO v_wallet FROM public.yteem_wallets WHERE member_uid = p_target_uid FOR UPDATE;
    v_prev := v_wallet.available_balance;
    IF p_direction = 'CREDIT' THEN
        v_new := v_prev + p_amount;
    ELSE
        IF v_prev < p_amount THEN
            RAISE EXCEPTION 'Cannot deduct ₹% from ₹% balance.', p_amount, v_prev;
        END IF;
        v_new := v_prev - p_amount;
    END IF;

    UPDATE public.yteem_wallets
    SET available_balance = v_new,
        total_earning = CASE WHEN p_direction = 'CREDIT' THEN total_earning + p_amount ELSE total_earning END,
        bonus_received = CASE WHEN p_direction = 'CREDIT' AND p_category = 'BONUS' THEN bonus_received + p_amount ELSE bonus_received END,
        referral_commission = CASE WHEN p_direction = 'CREDIT' AND p_category = 'REFERRAL_COMMISSION' THEN referral_commission + p_amount ELSE referral_commission END,
        story_earning = CASE WHEN p_direction = 'CREDIT' AND p_category = 'STORY_PAYMENT' THEN story_earning + p_amount ELSE story_earning END,
        penalty_deduction = CASE WHEN p_direction = 'DEBIT' AND p_category = 'PENALTY' THEN penalty_deduction + p_amount ELSE penalty_deduction END,
        updated_at = now()
    WHERE member_uid = p_target_uid;

    v_tx_code := 'TX' || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');
    v_clean_note := left(coalesce(nullif(trim(p_note), ''), p_category), 300);

    INSERT INTO public.yteem_transactions (
        tx_code, member_uid, member_code, amount, direction, reason_category,
        reason_note, previous_balance, new_balance, admin_uid, status
    ) VALUES (
        v_tx_code, p_target_uid, v_wallet.member_code, p_amount, p_direction, p_category,
        v_clean_note, v_prev, v_new, v_actor_uid, 'COMPLETED'
    ) RETURNING id INTO v_tx_id;

    INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id)
    VALUES (
        p_target_uid,
        CASE WHEN p_direction = 'CREDIT' THEN 'WALLET_CREDIT' ELSE 'WALLET_DEBIT' END,
        left(CASE WHEN p_direction = 'CREDIT' THEN 'Wallet Credited +₹' || p_amount ELSE 'Wallet Debited -₹' || p_amount END, 120),
        left(replace(CASE WHEN p_category = 'ADMIN_ADJUSTMENT' THEN 'ACCOUNT ADJUSTMENT' ELSE p_category END, '_', ' ') || ': ' || v_clean_note, 500),
        v_tx_id::text
    );

    INSERT INTO public.yteem_audit_logs (actor_uid, actor_name, action, target_type, target_id, details)
    VALUES (
        v_actor_uid, coalesce(v_actor_name, 'Admin'), 'WALLET_' || p_direction, 'WALLET',
        p_target_uid, v_wallet.member_code || ': ' || p_direction || ' ₹' || p_amount || ' (' || p_category || ') -> Bal ₹' || v_new
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_reverse_transaction(p_tx_id uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_actor_uid text;
    v_actor_name text;
    v_tx record;
    v_wallet record;
    v_rev_dir text;
    v_prev bigint;
    v_new bigint;
    v_adj_code text;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required.';
    END IF;
    v_actor_uid := public.yteem_session_uid();
    SELECT full_name INTO v_actor_name FROM public.yteem_users WHERE uid = v_actor_uid;

    SELECT * INTO v_tx FROM public.yteem_transactions WHERE id = p_tx_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Transaction not found.';
    END IF;
    IF v_tx.status = 'REVERSED' THEN
        RAISE EXCEPTION 'Transaction is already reversed.';
    END IF;

    SELECT * INTO v_wallet FROM public.yteem_wallets WHERE member_uid = v_tx.member_uid FOR UPDATE;
    v_rev_dir := CASE WHEN v_tx.direction = 'CREDIT' THEN 'DEBIT' ELSE 'CREDIT' END;
    v_prev := v_wallet.available_balance;
    IF v_rev_dir = 'CREDIT' THEN
        v_new := v_prev + v_tx.amount;
    ELSE
        IF v_prev < v_tx.amount THEN
            RAISE EXCEPTION 'Insufficient member balance to reverse credit.';
        END IF;
        v_new := v_prev - v_tx.amount;
    END IF;

    UPDATE public.yteem_transactions SET status = 'REVERSED' WHERE id = p_tx_id;
    UPDATE public.yteem_wallets SET available_balance = v_new, updated_at = now() WHERE member_uid = v_tx.member_uid;

    v_adj_code := 'TX' || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');
    INSERT INTO public.yteem_transactions (
        tx_code, member_uid, member_code, amount, direction, reason_category,
        reason_note, previous_balance, new_balance, admin_uid, status
    ) VALUES (
        v_adj_code, v_tx.member_uid, v_tx.member_code, v_tx.amount, v_rev_dir, 'ADMIN_ADJUSTMENT',
        'Audited reversal of ' || v_tx.tx_code, v_prev, v_new, v_actor_uid, 'COMPLETED'
    );

    INSERT INTO public.yteem_audit_logs (actor_uid, actor_name, action, target_type, target_id, details)
    VALUES (
        v_actor_uid, coalesce(v_actor_name, 'Admin'), 'REVERSE_TRANSACTION', 'TRANSACTION',
        p_tx_id::text, 'Reversed ' || v_tx.tx_code || ' (' || v_tx.member_code || ') ₹' || v_tx.amount
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_process_withdrawal(
    p_withdrawal_id uuid,
    p_new_status text,
    p_payment_ref_id text DEFAULT NULL,
    p_payment_proof_image text DEFAULT NULL,
    p_remarks text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_actor_uid text;
    v_actor_name text;
    v_wd record;
    v_wallet record;
    v_tx_code text;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required.';
    END IF;
    v_actor_uid := public.yteem_session_uid();
    SELECT full_name INTO v_actor_name FROM public.yteem_users WHERE uid = v_actor_uid;

    SELECT * INTO v_wd FROM public.yteem_withdrawals WHERE id = p_withdrawal_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Withdrawal request not found.';
    END IF;
    IF v_wd.status IN ('PAID', 'REJECTED') THEN
        RAISE EXCEPTION 'This withdrawal request is already finalized.';
    END IF;
    IF p_new_status = 'PAID' AND coalesce(trim(p_payment_ref_id), '') = '' AND coalesce(trim(p_payment_proof_image), '') = '' THEN
        RAISE EXCEPTION 'Enter UTR / Transaction ID or attach payment proof before marking PAID.';
    END IF;

    SELECT * INTO v_wallet FROM public.yteem_wallets WHERE member_uid = v_wd.member_uid FOR UPDATE;

    UPDATE public.yteem_withdrawals
    SET status = p_new_status,
        admin_remarks = coalesce(nullif(left(trim(coalesce(p_remarks, '')), 500), ''), admin_remarks),
        payment_ref_id = coalesce(nullif(left(trim(coalesce(p_payment_ref_id, '')), 100), ''), payment_ref_id),
        payment_proof_image = coalesce(nullif(p_payment_proof_image, ''), payment_proof_image),
        paid_at = CASE WHEN p_new_status = 'PAID' THEN now() ELSE paid_at END,
        updated_at = now()
    WHERE id = p_withdrawal_id;

    IF p_new_status = 'PAID' THEN
        UPDATE public.yteem_wallets
        SET pending_withdrawal = GREATEST(0, pending_withdrawal - v_wd.amount),
            total_withdrawn = total_withdrawn + v_wd.amount,
            updated_at = now()
        WHERE member_uid = v_wd.member_uid;

        v_tx_code := 'TX' || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');
        INSERT INTO public.yteem_transactions (
            tx_code, member_uid, member_code, amount, direction, reason_category,
            reason_note, previous_balance, new_balance, admin_uid, status
        ) VALUES (
            v_tx_code, v_wd.member_uid, v_wd.member_code, v_wd.amount, 'DEBIT', 'WITHDRAWAL',
            left(trim('Payout Settled (' || v_wd.request_code || ') ' || coalesce(p_payment_ref_id, '')), 300),
            v_wallet.available_balance + v_wd.amount, v_wallet.available_balance, v_actor_uid, 'COMPLETED'
        );
    ELSIF p_new_status = 'REJECTED' THEN
        UPDATE public.yteem_wallets
        SET available_balance = available_balance + v_wd.amount,
            pending_withdrawal = GREATEST(0, pending_withdrawal - v_wd.amount),
            updated_at = now()
        WHERE member_uid = v_wd.member_uid;
    END IF;

    INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id)
    VALUES (
        v_wd.member_uid, 'WITHDRAWAL',
        left('Withdrawal ' || v_wd.request_code || ': ' || p_new_status, 120),
        left('Payout ₹' || v_wd.amount || ' · ' || coalesce(nullif(trim(coalesce(p_remarks, '')), ''), p_new_status), 500),
        p_withdrawal_id::text
    );

    INSERT INTO public.yteem_audit_logs (actor_uid, actor_name, action, target_type, target_id, details)
    VALUES (
        v_actor_uid, coalesce(v_actor_name, 'Admin'), 'WITHDRAWAL_' || p_new_status, 'WITHDRAWAL',
        p_withdrawal_id::text, v_wd.request_code || ' ₹' || v_wd.amount || ' -> ' || p_new_status
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_verify_task(
    p_task_id uuid,
    p_approve boolean,
    p_remarks text DEFAULT '',
    p_rejection_reason text DEFAULT ''
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_actor_uid text;
    v_actor_name text;
    v_task record;
    v_wallet record;
    v_new_status text;
    v_clean_remarks text;
    v_clean_reject text;
    v_tx_code text;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required.';
    END IF;
    v_actor_uid := public.yteem_session_uid();
    SELECT full_name INTO v_actor_name FROM public.yteem_users WHERE uid = v_actor_uid;
    SELECT * INTO v_task FROM public.yteem_tasks WHERE id = p_task_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Task not found.';
    END IF;

    v_new_status := CASE WHEN p_approve THEN 'APPROVED' ELSE 'REJECTED' END;
    v_clean_remarks := left(trim(coalesce(p_remarks, '')), 1000);
    v_clean_reject := left(coalesce(nullif(trim(coalesce(p_rejection_reason, '')), ''), v_clean_remarks), 1000);

    UPDATE public.yteem_tasks
    SET status = v_new_status,
        admin_remarks = v_clean_remarks,
        rejection_reason = CASE WHEN p_approve THEN rejection_reason ELSE v_clean_reject END,
        updated_at = now()
    WHERE id = p_task_id;

    IF p_approve THEN
        UPDATE public.yteem_users
        SET total_completed_work = total_completed_work + 1, updated_at = now()
        WHERE uid = v_task.assigned_to_uid;

        IF v_task.reward_amount > 0 THEN
            SELECT * INTO v_wallet FROM public.yteem_wallets WHERE member_uid = v_task.assigned_to_uid FOR UPDATE;
            IF FOUND THEN
                UPDATE public.yteem_wallets
                SET available_balance = available_balance + v_task.reward_amount,
                    total_earning = total_earning + v_task.reward_amount,
                    updated_at = now()
                WHERE member_uid = v_task.assigned_to_uid;

                v_tx_code := 'TX' || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');
                INSERT INTO public.yteem_transactions (
                    tx_code, member_uid, member_code, amount, direction, reason_category,
                    reason_note, previous_balance, new_balance, admin_uid, status
                ) VALUES (
                    v_tx_code, v_task.assigned_to_uid, v_task.assigned_to_code, v_task.reward_amount,
                    'CREDIT', 'WORK_REWARD', left('Approved task ' || v_task.task_code, 300),
                    v_wallet.available_balance, v_wallet.available_balance + v_task.reward_amount,
                    v_actor_uid, 'COMPLETED'
                );
            END IF;
        END IF;
    END IF;

    INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id)
    VALUES (
        v_task.assigned_to_uid,
        CASE WHEN p_approve THEN 'WORK_APPROVED' ELSE 'WORK_REJECTED' END,
        left(CASE WHEN p_approve THEN 'Work Approved: ' || v_task.task_code ELSE 'Work Rejected: ' || v_task.task_code END, 120),
        left(CASE WHEN p_approve THEN
            'Approved! ' || CASE WHEN v_task.reward_amount > 0 THEN 'Credited ₹' || v_task.reward_amount ELSE coalesce(nullif(v_clean_remarks, ''), 'Great work!') END
        ELSE
            coalesce(nullif(v_clean_reject, ''), 'Task requires revision. Check review remarks.')
        END, 500),
        p_task_id::text
    );

    INSERT INTO public.yteem_audit_logs (actor_uid, actor_name, action, target_type, target_id, details)
    VALUES (
        v_actor_uid, coalesce(v_actor_name, 'Admin'),
        CASE WHEN p_approve THEN 'APPROVE_TASK' ELSE 'REJECT_TASK' END,
        'TASK', p_task_id::text, v_task.task_code || ' -> ' || v_new_status
    );
END;
$$;

GRANT EXECUTE ON FUNCTION public.yteem_register(text, text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_login(text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_logout(text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_validate_session(text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_update_admin_credentials(text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_toggle_like(uuid, boolean) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_add_comment(uuid, text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_delete_comment(uuid, uuid) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_report_post(uuid, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_add_creator(text, text, text, text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_request_withdrawal(bigint, text, text, text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_adjust_wallet(text, bigint, text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_reverse_transaction(uuid) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_process_withdrawal(uuid, text, text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_verify_task(uuid, boolean, text, text) TO anon, authenticated;

-- ----------------------------------------------------------------------------
-- 5. STRICT ROW LEVEL SECURITY (RLS) ON EVERY TABLE
-- ----------------------------------------------------------------------------

ALTER TABLE public.yteem_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_users ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_user_secrets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_admin_credentials ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_admin_notes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_posts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_post_likes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_post_comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_saved_posts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_post_reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_tasks ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_task_comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_creators ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_targets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_personal_notes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_wallets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_withdrawals ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_support_tickets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_announcements ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_audit_logs ENABLE ROW LEVEL SECURITY;

-- Notice: yteem_user_secrets, yteem_admin_credentials, yteem_sessions intentionally have ZERO policies (denied to all REST clients!).

-- yteem_settings
DROP POLICY IF EXISTS "settings_read" ON public.yteem_settings;
CREATE POLICY "settings_read" ON public.yteem_settings FOR SELECT USING (true);
DROP POLICY IF EXISTS "settings_admin_write" ON public.yteem_settings;
CREATE POLICY "settings_admin_write" ON public.yteem_settings FOR ALL USING (public.yteem_session_is_admin()) WITH CHECK (public.yteem_session_is_admin());

-- yteem_users
DROP POLICY IF EXISTS "users_read_self_or_admin" ON public.yteem_users;
CREATE POLICY "users_read_self_or_admin" ON public.yteem_users FOR SELECT USING (uid = public.yteem_session_uid() OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "users_update_self_or_admin" ON public.yteem_users;
CREATE POLICY "users_update_self_or_admin" ON public.yteem_users FOR UPDATE USING (uid = public.yteem_session_uid() OR public.yteem_session_is_admin()) WITH CHECK (uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

-- yteem_admin_notes (Admin-only)
DROP POLICY IF EXISTS "admin_notes_admin_only" ON public.yteem_admin_notes;
CREATE POLICY "admin_notes_admin_only" ON public.yteem_admin_notes FOR ALL USING (public.yteem_session_is_admin()) WITH CHECK (public.yteem_session_is_admin());

-- yteem_posts
DROP POLICY IF EXISTS "posts_read_active" ON public.yteem_posts;
CREATE POLICY "posts_read_active" ON public.yteem_posts FOR SELECT USING (public.yteem_session_is_active());
DROP POLICY IF EXISTS "posts_insert_active" ON public.yteem_posts;
CREATE POLICY "posts_insert_active" ON public.yteem_posts FOR INSERT WITH CHECK (public.yteem_session_is_active() AND author_uid = public.yteem_session_uid());
DROP POLICY IF EXISTS "posts_update_author_or_admin" ON public.yteem_posts;
CREATE POLICY "posts_update_author_or_admin" ON public.yteem_posts FOR UPDATE USING (author_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "posts_delete_author_or_admin" ON public.yteem_posts;
CREATE POLICY "posts_delete_author_or_admin" ON public.yteem_posts FOR DELETE USING (author_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

-- yteem_post_likes & yteem_post_comments
DROP POLICY IF EXISTS "post_likes_read_active" ON public.yteem_post_likes;
CREATE POLICY "post_likes_read_active" ON public.yteem_post_likes FOR SELECT USING (public.yteem_session_is_active());

DROP POLICY IF EXISTS "post_comments_read_active" ON public.yteem_post_comments;
CREATE POLICY "post_comments_read_active" ON public.yteem_post_comments FOR SELECT USING (public.yteem_session_is_active());
DROP POLICY IF EXISTS "post_comments_update_author_or_admin" ON public.yteem_post_comments;
CREATE POLICY "post_comments_update_author_or_admin" ON public.yteem_post_comments FOR UPDATE USING (author_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

-- yteem_saved_posts
DROP POLICY IF EXISTS "saved_posts_self" ON public.yteem_saved_posts;
CREATE POLICY "saved_posts_self" ON public.yteem_saved_posts FOR ALL USING (user_id = public.yteem_session_uid()) WITH CHECK (user_id = public.yteem_session_uid());

-- yteem_post_reports
DROP POLICY IF EXISTS "reports_admin_all" ON public.yteem_post_reports;
CREATE POLICY "reports_admin_all" ON public.yteem_post_reports FOR ALL USING (public.yteem_session_is_admin()) WITH CHECK (public.yteem_session_is_admin());

-- yteem_conversations & yteem_messages (1:1 isolated per member + Admin)
DROP POLICY IF EXISTS "conversations_self_or_admin" ON public.yteem_conversations;
CREATE POLICY "conversations_self_or_admin" ON public.yteem_conversations FOR ALL
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin())
    WITH CHECK (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

DROP POLICY IF EXISTS "messages_self_or_admin_select" ON public.yteem_messages;
CREATE POLICY "messages_self_or_admin_select" ON public.yteem_messages FOR SELECT
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "messages_self_or_admin_insert" ON public.yteem_messages;
CREATE POLICY "messages_self_or_admin_insert" ON public.yteem_messages FOR INSERT
    WITH CHECK (
        sender_uid = public.yteem_session_uid()
        AND (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin())
    );
DROP POLICY IF EXISTS "messages_self_or_admin_update" ON public.yteem_messages;
CREATE POLICY "messages_self_or_admin_update" ON public.yteem_messages FOR UPDATE
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "messages_sender_or_admin_delete" ON public.yteem_messages;
CREATE POLICY "messages_sender_or_admin_delete" ON public.yteem_messages FOR DELETE
    USING (sender_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

-- yteem_tasks & yteem_task_comments
DROP POLICY IF EXISTS "tasks_read_owner_or_admin" ON public.yteem_tasks;
CREATE POLICY "tasks_read_owner_or_admin" ON public.yteem_tasks FOR SELECT
    USING (assigned_to_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "tasks_admin_insert_delete" ON public.yteem_tasks;
CREATE POLICY "tasks_admin_insert_delete" ON public.yteem_tasks FOR INSERT
    WITH CHECK (public.yteem_session_is_admin());
DROP POLICY IF EXISTS "tasks_update_owner_or_admin" ON public.yteem_tasks;
CREATE POLICY "tasks_update_owner_or_admin" ON public.yteem_tasks FOR UPDATE
    USING (assigned_to_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

DROP POLICY IF EXISTS "task_comments_owner_or_admin" ON public.yteem_task_comments;
CREATE POLICY "task_comments_owner_or_admin" ON public.yteem_task_comments FOR ALL
    USING (assigned_to_uid = public.yteem_session_uid() OR public.yteem_session_is_admin())
    WITH CHECK (author_uid = public.yteem_session_uid() AND (assigned_to_uid = public.yteem_session_uid() OR public.yteem_session_is_admin()));

-- yteem_creators
DROP POLICY IF EXISTS "creators_owner_or_admin" ON public.yteem_creators;
CREATE POLICY "creators_owner_or_admin" ON public.yteem_creators FOR ALL
    USING (assigned_to_uid = public.yteem_session_uid() OR public.yteem_session_is_admin())
    WITH CHECK (assigned_to_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

-- yteem_targets
DROP POLICY IF EXISTS "targets_read_owner_or_admin" ON public.yteem_targets;
CREATE POLICY "targets_read_owner_or_admin" ON public.yteem_targets FOR SELECT
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "targets_admin_write" ON public.yteem_targets;
CREATE POLICY "targets_admin_write" ON public.yteem_targets FOR ALL
    USING (public.yteem_session_is_admin()) WITH CHECK (public.yteem_session_is_admin());

-- yteem_personal_notes
DROP POLICY IF EXISTS "personal_notes_self" ON public.yteem_personal_notes;
CREATE POLICY "personal_notes_self" ON public.yteem_personal_notes FOR ALL
    USING (user_id = public.yteem_session_uid()) WITH CHECK (user_id = public.yteem_session_uid());

-- yteem_wallets, yteem_transactions, yteem_withdrawals (Read-only for members; mutations via atomic RPCs!)
DROP POLICY IF EXISTS "wallets_read_self_or_admin" ON public.yteem_wallets;
CREATE POLICY "wallets_read_self_or_admin" ON public.yteem_wallets FOR SELECT
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

DROP POLICY IF EXISTS "tx_read_self_or_admin" ON public.yteem_transactions;
CREATE POLICY "tx_read_self_or_admin" ON public.yteem_transactions FOR SELECT
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

DROP POLICY IF EXISTS "withdrawals_read_self_or_admin" ON public.yteem_withdrawals;
CREATE POLICY "withdrawals_read_self_or_admin" ON public.yteem_withdrawals FOR SELECT
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

-- yteem_notifications
DROP POLICY IF EXISTS "notifications_self_or_admin_read" ON public.yteem_notifications;
CREATE POLICY "notifications_self_or_admin_read" ON public.yteem_notifications FOR SELECT
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "notifications_self_update_delete" ON public.yteem_notifications;
CREATE POLICY "notifications_self_update_delete" ON public.yteem_notifications FOR UPDATE
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "notifications_self_delete" ON public.yteem_notifications;
CREATE POLICY "notifications_self_delete" ON public.yteem_notifications FOR DELETE
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "notifications_admin_insert" ON public.yteem_notifications;
CREATE POLICY "notifications_admin_insert" ON public.yteem_notifications FOR INSERT
    WITH CHECK (public.yteem_session_is_admin());

-- yteem_support_tickets
DROP POLICY IF EXISTS "tickets_self_or_admin_select" ON public.yteem_support_tickets;
CREATE POLICY "tickets_self_or_admin_select" ON public.yteem_support_tickets FOR SELECT
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "tickets_self_insert" ON public.yteem_support_tickets;
CREATE POLICY "tickets_self_insert" ON public.yteem_support_tickets FOR INSERT
    WITH CHECK (member_uid = public.yteem_session_uid() AND public.yteem_session_is_active());
DROP POLICY IF EXISTS "tickets_self_or_admin_update" ON public.yteem_support_tickets;
CREATE POLICY "tickets_self_or_admin_update" ON public.yteem_support_tickets FOR UPDATE
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

-- yteem_announcements
DROP POLICY IF EXISTS "announcements_read_active" ON public.yteem_announcements;
CREATE POLICY "announcements_read_active" ON public.yteem_announcements FOR SELECT
    USING (public.yteem_session_is_active());
DROP POLICY IF EXISTS "announcements_admin_write" ON public.yteem_announcements;
CREATE POLICY "announcements_admin_write" ON public.yteem_announcements FOR ALL
    USING (public.yteem_session_is_admin()) WITH CHECK (public.yteem_session_is_admin());

-- yteem_audit_logs (Admin-only)
DROP POLICY IF EXISTS "audit_logs_admin_only" ON public.yteem_audit_logs;
CREATE POLICY "audit_logs_admin_only" ON public.yteem_audit_logs FOR ALL
    USING (public.yteem_session_is_admin()) WITH CHECK (public.yteem_session_is_admin());

-- ----------------------------------------------------------------------------
-- 6. SUPABASE HD PHOTO STORAGE BUCKET & POLICIES (yteem-media)
-- ----------------------------------------------------------------------------

INSERT INTO storage.buckets (id, name, public)
VALUES ('yteem-media', 'yteem-media', true)
ON CONFLICT (id) DO UPDATE SET public = true;

DROP POLICY IF EXISTS "yteem_media_public_read" ON storage.objects;
CREATE POLICY "yteem_media_public_read" ON storage.objects
    FOR SELECT USING (bucket_id = 'yteem-media');

DROP POLICY IF EXISTS "yteem_media_app_upload" ON storage.objects;
CREATE POLICY "yteem_media_app_upload" ON storage.objects
    FOR INSERT WITH CHECK (bucket_id = 'yteem-media');

DROP POLICY IF EXISTS "yteem_media_app_update" ON storage.objects;
CREATE POLICY "yteem_media_app_update" ON storage.objects
    FOR UPDATE USING (bucket_id = 'yteem-media');

-- ----------------------------------------------------------------------------
-- 7. ADVANCED CREATOR TASK & EARNING SYSTEM (YouTube, Instagram, Facebook)
--    100% Idempotent — safe to run on existing databases with zero data loss
-- ----------------------------------------------------------------------------

ALTER TABLE public.yteem_users ADD COLUMN IF NOT EXISTS verified_followers bigint NOT NULL DEFAULT 0 CHECK (verified_followers >= 0);
ALTER TABLE public.yteem_users ADD COLUMN IF NOT EXISTS followers_verified boolean NOT NULL DEFAULT false;
ALTER TABLE public.yteem_users ADD COLUMN IF NOT EXISTS youtube_channel_url text;
ALTER TABLE public.yteem_users ADD COLUMN IF NOT EXISTS facebook_profile_url text;
ALTER TABLE public.yteem_users ADD COLUMN IF NOT EXISTS referred_by_code text;
ALTER TABLE public.yteem_users ADD COLUMN IF NOT EXISTS referral_count bigint NOT NULL DEFAULT 0 CHECK (referral_count >= 0);

CREATE TABLE IF NOT EXISTS public.yteem_task_campaigns (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    campaign_code text NOT NULL,
    platform text NOT NULL CHECK (platform IN ('YOUTUBE', 'INSTAGRAM', 'FACEBOOK')),
    category text NOT NULL CHECK (category IN ('VIDEO_TASK', 'STORY_TASK', 'REEL_TASK')),
    title text NOT NULL,
    instructions text NOT NULL DEFAULT '',
    video_url text,
    reward_amount bigint NOT NULL DEFAULT 0 CHECK (reward_amount >= 0),
    use_follower_chart boolean NOT NULL DEFAULT false,
    enabled boolean NOT NULL DEFAULT true,
    deadline_at timestamptz,
    created_by_uid text NOT NULL DEFAULT 'admin_owner_001',
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.yteem_task_submissions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    submission_code text NOT NULL,
    campaign_id uuid NOT NULL REFERENCES public.yteem_task_campaigns(id) ON DELETE CASCADE,
    campaign_code text NOT NULL DEFAULT '',
    campaign_title text NOT NULL DEFAULT '',
    platform text NOT NULL CHECK (platform IN ('YOUTUBE', 'INSTAGRAM', 'FACEBOOK')),
    category text NOT NULL CHECK (category IN ('VIDEO_TASK', 'STORY_TASK', 'REEL_TASK')),
    creator_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    creator_code text NOT NULL,
    creator_name text NOT NULL,
    submitted_link text NOT NULL,
    normalized_link text NOT NULL,
    verified_followers_snapshot bigint NOT NULL DEFAULT 0,
    calculated_reward bigint NOT NULL DEFAULT 0 CHECK (calculated_reward >= 0),
    status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    admin_remarks text,
    rejection_reason text,
    reviewed_by_uid text,
    reviewed_at timestamptz,
    claim_unlock_at timestamptz NOT NULL DEFAULT (now() + interval '5 hours'),
    reward_claimed boolean NOT NULL DEFAULT false,
    reward_claimed_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- Idempotent migration for existing databases
ALTER TABLE public.yteem_task_submissions
    ADD COLUMN IF NOT EXISTS claim_unlock_at timestamptz NOT NULL DEFAULT (now() + interval '5 hours'),
    ADD COLUMN IF NOT EXISTS reward_claimed boolean NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS reward_claimed_at timestamptz;

-- Backfill legacy approved rows that already received wallet credit so they cannot be claimed twice
UPDATE public.yteem_task_submissions s
SET reward_claimed = true,
    reward_claimed_at = coalesce(s.reviewed_at, s.updated_at, now())
WHERE s.status = 'APPROVED'
  AND s.reward_claimed = false
  AND EXISTS (
      SELECT 1 FROM public.yteem_transactions t
      WHERE t.member_uid = s.creator_uid
        AND t.direction = 'CREDIT'
        AND t.reason_note LIKE '%' || s.submission_code || '%'
  );

CREATE INDEX IF NOT EXISTS idx_yteem_campaigns_enabled ON public.yteem_task_campaigns (enabled, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_yteem_submissions_creator ON public.yteem_task_submissions (creator_uid, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_yteem_submissions_status ON public.yteem_task_submissions (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_yteem_submissions_norm_link ON public.yteem_task_submissions (normalized_link);

-- Exact Instagram Story Reward Chart (Followers -> INR)
CREATE OR REPLACE FUNCTION public.yteem_ig_story_reward(p_followers bigint)
RETURNS bigint
LANGUAGE sql
IMMUTABLE
AS $$
    SELECT CASE
        WHEN coalesce(p_followers, 0) <= 500 THEN 15::bigint
        WHEN p_followers <= 1000 THEN 25::bigint
        WHEN p_followers <= 5000 THEN 100::bigint
        WHEN p_followers <= 10000 THEN 500::bigint
        WHEN p_followers <= 50000 THEN 1000::bigint
        WHEN p_followers <= 100000 THEN 10000::bigint
        WHEN p_followers <= 500000 THEN 35000::bigint
        ELSE 50000::bigint
    END;
$$;

-- Normalize submitted URLs for strict duplicate link detection
CREATE OR REPLACE FUNCTION public.yteem_normalize_link(p_url text)
RETURNS text
LANGUAGE sql
IMMUTABLE
AS $$
    SELECT rtrim(
        regexp_replace(
            regexp_replace(lower(trim(coalesce(p_url, ''))), '^https?://(www\.)?', ''),
            '\?.*$',
            ''
        ),
        '/'
    );
$$;

-- Creator link-only submission RPC (duplicate-safe, server-calculated reward)
CREATE OR REPLACE FUNCTION public.yteem_submit_campaign_task(
    p_campaign_id uuid,
    p_link text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_user record;
    v_camp record;
    v_clean_link text;
    v_norm_link text;
    v_reward bigint;
    v_code text;
    v_sub_id uuid;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;

    v_uid := public.yteem_session_uid();
    v_clean_link := trim(coalesce(p_link, ''));
    IF length(v_clean_link) < 10 OR v_clean_link !~* '^https?://[^\s]+\.[^\s]+$' THEN
        RAISE EXCEPTION 'Enter a valid task link starting with https://';
    END IF;
    IF length(v_clean_link) > 500 THEN
        RAISE EXCEPTION 'Submitted link is too long.';
    END IF;

    v_norm_link := public.yteem_normalize_link(v_clean_link);

    SELECT * INTO v_camp FROM public.yteem_task_campaigns WHERE id = p_campaign_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Task campaign not found.';
    END IF;
    IF NOT v_camp.enabled THEN
        RAISE EXCEPTION 'This task is currently paused.';
    END IF;
    IF v_camp.deadline_at IS NOT NULL AND v_camp.deadline_at < now() THEN
        RAISE EXCEPTION 'This task deadline has passed.';
    END IF;

    -- Platform link domain sanity check
    IF v_camp.platform = 'YOUTUBE' AND v_norm_link NOT LIKE '%youtube.com%' AND v_norm_link NOT LIKE '%youtu.be%' THEN
        RAISE EXCEPTION 'Please submit a valid YouTube video link (youtube.com or youtu.be).';
    ELSIF v_camp.platform = 'INSTAGRAM' AND v_norm_link NOT LIKE '%instagram.com%' AND v_norm_link NOT LIKE '%instagr.am%' THEN
        RAISE EXCEPTION 'Please submit a valid Instagram Story or Reel link (instagram.com).';
    ELSIF v_camp.platform = 'FACEBOOK' AND v_norm_link NOT LIKE '%facebook.com%' AND v_norm_link NOT LIKE '%fb.watch%' AND v_norm_link NOT LIKE '%fb.com%' THEN
        RAISE EXCEPTION 'Please submit a valid Facebook Story or Reel link (facebook.com or fb.watch).';
    END IF;

    -- Global duplicate link check across all non-rejected submissions
    IF EXISTS (
        SELECT 1 FROM public.yteem_task_submissions
        WHERE normalized_link = v_norm_link
          AND status IN ('PENDING', 'APPROVED')
    ) THEN
        RAISE EXCEPTION 'Duplicate link detected: this link has already been submitted.';
    END IF;

    -- Prevent duplicate active submission by the same creator on the same campaign
    IF EXISTS (
        SELECT 1 FROM public.yteem_task_submissions
        WHERE campaign_id = p_campaign_id
          AND creator_uid = v_uid
          AND status IN ('PENDING', 'APPROVED')
    ) THEN
        RAISE EXCEPTION 'You have already submitted this task. Wait for review or pick another task.';
    END IF;

    SELECT uid, member_code, full_name, verified_followers, followers_verified
    INTO v_user
    FROM public.yteem_users
    WHERE uid = v_uid;

    IF v_camp.use_follower_chart OR (v_camp.platform = 'INSTAGRAM' AND v_camp.category = 'STORY_TASK') THEN
        v_reward := public.yteem_ig_story_reward(v_user.verified_followers);
    ELSE
        v_reward := greatest(0, v_camp.reward_amount);
    END IF;

    v_code := 'SB' || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');

    INSERT INTO public.yteem_task_submissions (
        submission_code, campaign_id, campaign_code, campaign_title,
        platform, category, creator_uid, creator_code, creator_name,
        submitted_link, normalized_link, verified_followers_snapshot,
        calculated_reward, status, claim_unlock_at, reward_claimed
    ) VALUES (
        v_code, v_camp.id, v_camp.campaign_code, v_camp.title,
        v_camp.platform, v_camp.category, v_user.uid, v_user.member_code, v_user.full_name,
        v_clean_link, v_norm_link, coalesce(v_user.verified_followers, 0),
        v_reward, 'PENDING', now() + interval '5 hours', false
    ) RETURNING id INTO v_sub_id;

    RETURN jsonb_build_object(
        'id', v_sub_id,
        'submission_code', v_code,
        'calculated_reward', v_reward,
        'status', 'PENDING',
        'created_at', now(),
        'claim_unlock_at', now() + interval '5 hours'
    );
END;
$$;

-- Admin-only atomic review & wallet credit RPC (blocks double rewards!)
CREATE OR REPLACE FUNCTION public.yteem_admin_review_submission(
    p_submission_id uuid,
    p_approve boolean,
    p_final_reward bigint DEFAULT NULL,
    p_remarks text DEFAULT '',
    p_rejection_reason text DEFAULT ''
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_actor_uid text;
    v_actor_name text;
    v_sub record;
    v_wallet record;
    v_reward bigint;
    v_tx_code text;
    v_reason_cat text;
    v_clean_remarks text;
    v_clean_reject text;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required.';
    END IF;

    v_actor_uid := public.yteem_session_uid();
    SELECT full_name INTO v_actor_name FROM public.yteem_users WHERE uid = v_actor_uid;

    SELECT * INTO v_sub FROM public.yteem_task_submissions WHERE id = p_submission_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Submission not found.';
    END IF;
    IF v_sub.status <> 'PENDING' THEN
        RAISE EXCEPTION 'This submission has already been reviewed (%).', v_sub.status;
    END IF;

    v_clean_remarks := left(trim(coalesce(p_remarks, '')), 1000);
    v_clean_reject := left(coalesce(nullif(trim(coalesce(p_rejection_reason, '')), ''), v_clean_remarks), 1000);

    IF NOT p_approve AND length(v_clean_reject) < 2 THEN
        RAISE EXCEPTION 'Please enter a rejection reason.';
    END IF;

    v_reward := CASE
        WHEN p_final_reward IS NOT NULL AND p_final_reward >= 0 THEN least(p_final_reward, 10000000)
        ELSE v_sub.calculated_reward
    END;

    UPDATE public.yteem_task_submissions
    SET status = CASE WHEN p_approve THEN 'APPROVED' ELSE 'REJECTED' END,
        calculated_reward = v_reward,
        admin_remarks = v_clean_remarks,
        rejection_reason = CASE WHEN p_approve THEN NULL ELSE v_clean_reject END,
        reviewed_by_uid = v_actor_uid,
        reviewed_at = now(),
        updated_at = now()
    WHERE id = p_submission_id;

    IF p_approve THEN
        UPDATE public.yteem_users
        SET total_completed_work = total_completed_work + 1,
            updated_at = now()
        WHERE uid = v_sub.creator_uid;
    END IF;

    INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id)
    VALUES (
        v_sub.creator_uid,
        CASE WHEN p_approve THEN 'WORK_APPROVED' ELSE 'WORK_REJECTED' END,
        left(CASE WHEN p_approve THEN 'Task Approved: ' || v_sub.submission_code ELSE 'Task Rejected: ' || v_sub.submission_code END, 120),
        left(CASE WHEN p_approve THEN
            'Approved! Claim ₹' || v_reward || ' once your 5-hour countdown completes for ' || v_sub.campaign_title
        ELSE
            'Reason: ' || v_clean_reject
        END, 500),
        p_submission_id::text
    );

    INSERT INTO public.yteem_audit_logs (actor_uid, actor_name, action, target_type, target_id, details)
    VALUES (
        v_actor_uid, coalesce(v_actor_name, 'Admin'),
        CASE WHEN p_approve THEN 'APPROVE_SUBMISSION' ELSE 'REJECT_SUBMISSION' END,
        'SUBMISSION', p_submission_id::text,
        v_sub.submission_code || ' (' || v_sub.creator_code || ') ' || v_sub.platform || ' ₹' || v_reward
    );
END;
$$;

-- Member one-time Claim Reward RPC (strictly enforces: Server 5h timer + Admin Approval + One-Time Credit)
CREATE OR REPLACE FUNCTION public.yteem_claim_submission_reward(
    p_submission_id uuid
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_sub record;
    v_wallet record;
    v_unlock_at timestamptz;
    v_reward bigint;
    v_tx_code text;
    v_reason_cat text;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;

    v_uid := public.yteem_session_uid();

    SELECT * INTO v_sub
    FROM public.yteem_task_submissions
    WHERE id = p_submission_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Submission not found.';
    END IF;

    IF v_sub.creator_uid <> v_uid THEN
        RAISE EXCEPTION 'You can only claim your own submission.';
    END IF;

    IF v_sub.status = 'REJECTED' THEN
        RAISE EXCEPTION 'Rejected task cannot be claimed.';
    END IF;

    IF v_sub.status <> 'APPROVED' THEN
        RAISE EXCEPTION 'Pending Admin approval. Reward unlocks after approval.';
    END IF;

    IF v_sub.reward_claimed THEN
        RAISE EXCEPTION 'Reward already claimed for this submission.';
    END IF;

    v_unlock_at := coalesce(v_sub.claim_unlock_at, v_sub.created_at + interval '5 hours');
    IF now() < v_unlock_at THEN
        RAISE EXCEPTION '5-hour countdown is still running. Please wait until it reaches 00:00:00.';
    END IF;

    v_reward := greatest(0, coalesce(v_sub.calculated_reward, 0));

    UPDATE public.yteem_task_submissions
    SET reward_claimed = true,
        reward_claimed_at = now(),
        updated_at = now()
    WHERE id = p_submission_id;

    IF v_reward > 0 THEN
        INSERT INTO public.yteem_wallets (member_uid, member_code)
        VALUES (v_sub.creator_uid, v_sub.creator_code)
        ON CONFLICT (member_uid) DO NOTHING;

        SELECT * INTO v_wallet FROM public.yteem_wallets WHERE member_uid = v_sub.creator_uid FOR UPDATE;
        v_reason_cat := CASE WHEN v_sub.category = 'STORY_TASK' THEN 'STORY_PAYMENT' ELSE 'WORK_REWARD' END;

        UPDATE public.yteem_wallets
        SET available_balance = available_balance + v_reward,
            total_earning = total_earning + v_reward,
            story_earning = CASE WHEN v_sub.category = 'STORY_TASK' THEN story_earning + v_reward ELSE story_earning END,
            updated_at = now()
        WHERE member_uid = v_sub.creator_uid;

        v_tx_code := 'TX' || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');
        INSERT INTO public.yteem_transactions (
            tx_code, member_uid, member_code, amount, direction, reason_category,
            reason_note, previous_balance, new_balance, admin_uid, status
        ) VALUES (
            v_tx_code, v_sub.creator_uid, v_sub.creator_code, v_reward, 'CREDIT', v_reason_cat,
            left('Claimed ' || v_sub.platform || ' ' || replace(v_sub.category, '_', ' ') || ' (' || v_sub.submission_code || ')', 300),
            v_wallet.available_balance, v_wallet.available_balance + v_reward, coalesce(v_sub.reviewed_by_uid, v_uid), 'COMPLETED'
        );
    END IF;

    INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id)
    VALUES (
        v_sub.creator_uid,
        'WALLET_CREDIT',
        left('Reward Claimed: ' || v_sub.submission_code, 120),
        left('₹' || v_reward || ' credited to your Wallet for ' || v_sub.campaign_title, 500),
        p_submission_id::text
    );

    RETURN jsonb_build_object(
        'claimed', true,
        'reward', v_reward,
        'submission_code', v_sub.submission_code
    );
END;
$$;

-- Admin-only creator follower verification RPC
CREATE OR REPLACE FUNCTION public.yteem_admin_verify_followers(
    p_target_uid text,
    p_followers bigint,
    p_verified boolean
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_actor_uid text;
    v_actor_name text;
    v_target record;
    v_safe_followers bigint;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required.';
    END IF;

    v_actor_uid := public.yteem_session_uid();
    SELECT full_name INTO v_actor_name FROM public.yteem_users WHERE uid = v_actor_uid;
    SELECT uid, member_code INTO v_target FROM public.yteem_users WHERE uid = p_target_uid;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Creator profile not found.';
    END IF;

    v_safe_followers := greatest(0, least(coalesce(p_followers, 0), 100000000));

    UPDATE public.yteem_users
    SET verified_followers = v_safe_followers,
        followers_verified = coalesce(p_verified, false),
        updated_at = now()
    WHERE uid = p_target_uid;

    INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id)
    VALUES (
        p_target_uid,
        'ANNOUNCEMENT',
        CASE WHEN p_verified THEN 'Follower Tier Verified!' ELSE 'Follower Count Updated' END,
        'Verified Followers: ' || v_safe_followers || ' · IG Story Reward: ₹' || public.yteem_ig_story_reward(v_safe_followers),
        p_target_uid
    );

    INSERT INTO public.yteem_audit_logs (actor_uid, actor_name, action, target_type, target_id, details)
    VALUES (
        v_actor_uid, coalesce(v_actor_name, 'Admin'), 'VERIFY_FOLLOWERS', 'USER',
        p_target_uid, v_target.member_code || ': ' || v_safe_followers || ' followers (verified=' || p_verified || ')'
    );
END;
$$;

-- Creator Referral Code claim RPC (strict eligibility: one-time, no self-referral)
CREATE OR REPLACE FUNCTION public.yteem_claim_referral_code(p_referral_code text)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_me record;
    v_ref record;
    v_clean_code text;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;

    v_uid := public.yteem_session_uid();
    v_clean_code := upper(trim(coalesce(p_referral_code, '')));
    IF length(v_clean_code) < 3 THEN
        RAISE EXCEPTION 'Enter a valid referral code (e.g. YT1001).';
    END IF;

    SELECT uid, member_code, referred_by_code INTO v_me FROM public.yteem_users WHERE uid = v_uid FOR UPDATE;
    IF v_me.referred_by_code IS NOT NULL AND v_me.referred_by_code <> '' THEN
        RAISE EXCEPTION 'Referral code % is already linked to your account.', v_me.referred_by_code;
    END IF;
    IF upper(v_me.member_code) = v_clean_code THEN
        RAISE EXCEPTION 'You cannot use your own referral code.';
    END IF;

    SELECT uid, member_code, full_name INTO v_ref
    FROM public.yteem_users
    WHERE upper(member_code) = v_clean_code
      AND status = 'ACTIVE'
    LIMIT 1;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Referral code not found. Please check and try again.';
    END IF;

    UPDATE public.yteem_users
    SET referred_by_code = v_ref.member_code, updated_at = now()
    WHERE uid = v_uid;

    UPDATE public.yteem_users
    SET referral_count = referral_count + 1, updated_at = now()
    WHERE uid = v_ref.uid;

    INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id)
    VALUES (
        v_ref.uid,
        'ANNOUNCEMENT',
        'New Creator Referral!',
        v_me.member_code || ' joined using your referral code. Bonus unlocks after their first approved task.',
        v_uid
    );

    RETURN jsonb_build_object('referred_by', v_ref.member_code, 'referrer_name', v_ref.full_name);
END;
$$;

-- Direct inline Platform + Task Type link submission RPC (auto-matches or creates open task)
CREATE OR REPLACE FUNCTION public.yteem_submit_direct_task(
    p_platform text,
    p_category text,
    p_link text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_user record;
    v_camp record;
    v_clean_platform text;
    v_clean_category text;
    v_clean_link text;
    v_norm_link text;
    v_reward bigint;
    v_code text;
    v_camp_code text;
    v_sub_id uuid;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;

    v_uid := public.yteem_session_uid();
    v_clean_platform := upper(trim(coalesce(p_platform, '')));
    v_clean_category := upper(trim(coalesce(p_category, '')));
    IF v_clean_platform NOT IN ('YOUTUBE', 'INSTAGRAM', 'FACEBOOK') THEN
        RAISE EXCEPTION 'Invalid platform.';
    END IF;
    IF v_clean_category NOT IN ('VIDEO_TASK', 'STORY_TASK', 'REEL_TASK') THEN
        RAISE EXCEPTION 'Invalid task type.';
    END IF;

    v_clean_link := trim(coalesce(p_link, ''));
    IF length(v_clean_link) < 10 OR v_clean_link !~* '^https?://[^\s]+\.[^\s]+$' THEN
        RAISE EXCEPTION 'Enter a valid task link starting with https://';
    END IF;
    IF length(v_clean_link) > 500 THEN
        RAISE EXCEPTION 'Submitted link is too long.';
    END IF;

    v_norm_link := public.yteem_normalize_link(v_clean_link);

    IF v_clean_platform = 'YOUTUBE' AND v_norm_link NOT LIKE '%youtube.com%' AND v_norm_link NOT LIKE '%youtu.be%' THEN
        RAISE EXCEPTION 'Please submit a valid YouTube video link (youtube.com or youtu.be).';
    ELSIF v_clean_platform = 'INSTAGRAM' AND v_norm_link NOT LIKE '%instagram.com%' AND v_norm_link NOT LIKE '%instagr.am%' THEN
        RAISE EXCEPTION 'Please submit a valid Instagram Story or Reel link (instagram.com).';
    ELSIF v_clean_platform = 'FACEBOOK' AND v_norm_link NOT LIKE '%facebook.com%' AND v_norm_link NOT LIKE '%fb.watch%' AND v_norm_link NOT LIKE '%fb.com%' THEN
        RAISE EXCEPTION 'Please submit a valid Facebook Story or Reel link (facebook.com or fb.watch).';
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.yteem_task_submissions
        WHERE normalized_link = v_norm_link
          AND status IN ('PENDING', 'APPROVED')
    ) THEN
        RAISE EXCEPTION 'Duplicate link detected: this link has already been submitted.';
    END IF;

    -- Match the newest active campaign for this platform + category, or auto-create an open task
    SELECT * INTO v_camp
    FROM public.yteem_task_campaigns
    WHERE platform = v_clean_platform
      AND category = v_clean_category
      AND enabled = true
      AND (deadline_at IS NULL OR deadline_at >= now())
    ORDER BY created_at DESC
    LIMIT 1;

    IF NOT FOUND THEN
        v_camp_code := left(v_clean_platform, 2) || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');
        INSERT INTO public.yteem_task_campaigns (
            campaign_code, platform, category, title, instructions,
            reward_amount, use_follower_chart, enabled, created_by_uid
        ) VALUES (
            v_camp_code,
            v_clean_platform,
            v_clean_category,
            initcap(lower(v_clean_platform)) || ' ' || initcap(replace(lower(v_clean_category), '_', ' ')),
            'Submit your published link for verification.',
            0,
            (v_clean_platform = 'INSTAGRAM' AND v_clean_category = 'STORY_TASK'),
            true,
            v_uid
        ) RETURNING * INTO v_camp;
    END IF;

    SELECT uid, member_code, full_name, verified_followers, followers_verified
    INTO v_user
    FROM public.yteem_users
    WHERE uid = v_uid;

    IF v_camp.use_follower_chart OR (v_clean_platform = 'INSTAGRAM' AND v_clean_category = 'STORY_TASK') THEN
        v_reward := public.yteem_ig_story_reward(v_user.verified_followers);
    ELSE
        v_reward := greatest(0, v_camp.reward_amount);
    END IF;

    v_code := 'SB' || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');

    INSERT INTO public.yteem_task_submissions (
        submission_code, campaign_id, campaign_code, campaign_title,
        platform, category, creator_uid, creator_code, creator_name,
        submitted_link, normalized_link, verified_followers_snapshot,
        calculated_reward, status, claim_unlock_at, reward_claimed
    ) VALUES (
        v_code, v_camp.id, v_camp.campaign_code, v_camp.title,
        v_clean_platform, v_clean_category, v_user.uid, v_user.member_code, v_user.full_name,
        v_clean_link, v_norm_link, coalesce(v_user.verified_followers, 0),
        v_reward, 'PENDING', now() + interval '5 hours', false
    ) RETURNING id INTO v_sub_id;

    RETURN jsonb_build_object(
        'id', v_sub_id,
        'submission_code', v_code,
        'calculated_reward', v_reward,
        'status', 'PENDING',
        'created_at', now(),
        'claim_unlock_at', now() + interval '5 hours'
    );
END;
$$;

GRANT EXECUTE ON FUNCTION public.yteem_ig_story_reward(bigint) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_normalize_link(text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_submit_campaign_task(uuid, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_submit_direct_task(text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_review_submission(uuid, boolean, bigint, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_claim_submission_reward(uuid) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_verify_followers(text, bigint, boolean) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_claim_referral_code(text) TO anon, authenticated;

-- Strict RLS on Creator Task Campaigns & Submissions
ALTER TABLE public.yteem_task_campaigns ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_task_submissions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "campaigns_read_enabled_or_admin" ON public.yteem_task_campaigns;
CREATE POLICY "campaigns_read_enabled_or_admin" ON public.yteem_task_campaigns FOR SELECT
    USING ((enabled = true AND public.yteem_session_is_active()) OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "campaigns_admin_all" ON public.yteem_task_campaigns;
CREATE POLICY "campaigns_admin_all" ON public.yteem_task_campaigns FOR ALL
    USING (public.yteem_session_is_admin()) WITH CHECK (public.yteem_session_is_admin());

DROP POLICY IF EXISTS "submissions_read_self_or_admin" ON public.yteem_task_submissions;
CREATE POLICY "submissions_read_self_or_admin" ON public.yteem_task_submissions FOR SELECT
    USING (creator_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());
DROP POLICY IF EXISTS "submissions_admin_all" ON public.yteem_task_submissions;
CREATE POLICY "submissions_admin_all" ON public.yteem_task_submissions FOR ALL
    USING (public.yteem_session_is_admin()) WITH CHECK (public.yteem_session_is_admin());

-- ----------------------------------------------------------------------------
-- 8. VIP BROADCAST PUSH NOTIFICATIONS (Reaches EVERY installed Android device)
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.yteem_broadcasts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    title text NOT NULL,
    body text NOT NULL,
    priority text NOT NULL DEFAULT 'VIP' CHECK (priority IN ('NORMAL', 'VIP', 'URGENT')),
    created_by_uid text NOT NULL DEFAULT 'admin_owner_001',
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_yteem_broadcasts_created ON public.yteem_broadcasts (created_at DESC);

ALTER TABLE public.yteem_broadcasts ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "broadcasts_public_read" ON public.yteem_broadcasts;
CREATE POLICY "broadcasts_public_read" ON public.yteem_broadcasts FOR SELECT
    USING (true);

DROP POLICY IF EXISTS "broadcasts_admin_write" ON public.yteem_broadcasts;
CREATE POLICY "broadcasts_admin_write" ON public.yteem_broadcasts FOR ALL
    USING (public.yteem_session_is_admin()) WITH CHECK (public.yteem_session_is_admin());

CREATE OR REPLACE FUNCTION public.yteem_admin_send_broadcast(
    p_title text,
    p_body text,
    p_priority text DEFAULT 'VIP'
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_actor_uid text;
    v_actor_name text;
    v_clean_title text;
    v_clean_body text;
    v_clean_priority text;
    v_broadcast_id uuid;
    v_recipient_count integer := 0;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required.';
    END IF;

    v_actor_uid := public.yteem_session_uid();
    SELECT full_name INTO v_actor_name FROM public.yteem_users WHERE uid = v_actor_uid;

    v_clean_title := left(trim(coalesce(p_title, '')), 120);
    v_clean_body := left(trim(coalesce(p_body, '')), 1000);
    v_clean_priority := CASE
        WHEN upper(coalesce(p_priority, 'VIP')) IN ('NORMAL', 'VIP', 'URGENT') THEN upper(p_priority)
        ELSE 'VIP'
    END;

    IF length(v_clean_title) < 2 OR length(v_clean_body) < 2 THEN
        RAISE EXCEPTION 'Title and message must be at least 2 characters.';
    END IF;

    INSERT INTO public.yteem_broadcasts (title, body, priority, created_by_uid)
    VALUES (v_clean_title, v_clean_body, v_clean_priority, v_actor_uid)
    RETURNING id INTO v_broadcast_id;

    -- Also mirror into announcements banner & member notifications bell
    INSERT INTO public.yteem_announcements (title, message, priority, admin_uid)
    VALUES (v_clean_title, v_clean_body, CASE WHEN v_clean_priority = 'URGENT' THEN 'URGENT' ELSE 'NORMAL' END, v_actor_uid);

    INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id, read)
    SELECT u.uid, 'ANNOUNCEMENT', v_clean_title, left(v_clean_body, 450), v_broadcast_id::text, false
    FROM public.yteem_users u
    WHERE u.status <> 'BLOCKED';

    GET DIAGNOSTICS v_recipient_count = ROW_COUNT;

    INSERT INTO public.yteem_audit_logs (actor_uid, actor_name, action, target_type, target_id, details)
    VALUES (
        v_actor_uid, coalesce(v_actor_name, 'Admin'), 'SEND_BROADCAST', 'BROADCAST',
        v_broadcast_id::text, v_clean_title || ' (' || v_recipient_count || ' members + all installed devices)'
    );

    RETURN jsonb_build_object(
        'id', v_broadcast_id,
        'recipients', v_recipient_count
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_delete_broadcast(p_broadcast_id uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required.';
    END IF;
    DELETE FROM public.yteem_broadcasts WHERE id = p_broadcast_id;
END;
$$;

GRANT EXECUTE ON FUNCTION public.yteem_admin_send_broadcast(text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_delete_broadcast(uuid) TO anon, authenticated;


