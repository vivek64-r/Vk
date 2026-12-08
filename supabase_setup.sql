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

    -- Every newly registered user starts with Yteem Helper AI enabled by default
    INSERT INTO public.yteem_conversations (
        member_uid, member_code, member_name, ai_enabled, ai_mode, handoff_status
    ) VALUES (
        v_uid, v_code, v_name, true, 'automatic', 'none'
    ) ON CONFLICT (member_uid) DO NOTHING;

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

-- ============================================================================
-- YTEEM HELPER AI CONTROL + BOSS COMMUNICATION CENTER (IDEMPOTENT UPGRADE)
-- ============================================================================

-- 1. Boss Meeting & Call Availability Config on yteem_settings
ALTER TABLE public.yteem_settings ADD COLUMN IF NOT EXISTS boss_meeting_start_time text NOT NULL DEFAULT '10:10';
ALTER TABLE public.yteem_settings ADD COLUMN IF NOT EXISTS boss_meeting_end_time text NOT NULL DEFAULT '16:00';
ALTER TABLE public.yteem_settings ADD COLUMN IF NOT EXISTS boss_timezone text NOT NULL DEFAULT 'Asia/Kolkata';
ALTER TABLE public.yteem_settings ADD COLUMN IF NOT EXISTS boss_meeting_duration_mins integer NOT NULL DEFAULT 15;
ALTER TABLE public.yteem_settings ADD COLUMN IF NOT EXISTS boss_meeting_buffer_mins integer NOT NULL DEFAULT 5;
ALTER TABLE public.yteem_settings ADD COLUMN IF NOT EXISTS boss_calls_enabled boolean NOT NULL DEFAULT true;

-- 2. Per-User AI Control & Manual Takeover Columns on yteem_conversations
-- Existing conversations automatically default to ai_enabled = true while preserving any existing values.
ALTER TABLE public.yteem_conversations ADD COLUMN IF NOT EXISTS ai_enabled boolean NOT NULL DEFAULT true;
ALTER TABLE public.yteem_conversations ADD COLUMN IF NOT EXISTS ai_mode text NOT NULL DEFAULT 'automatic';
ALTER TABLE public.yteem_conversations ADD COLUMN IF NOT EXISTS handoff_status text NOT NULL DEFAULT 'none';
ALTER TABLE public.yteem_conversations ADD COLUMN IF NOT EXISTS ai_updated_by text;
ALTER TABLE public.yteem_conversations ADD COLUMN IF NOT EXISTS ai_updated_at timestamptz;
ALTER TABLE public.yteem_conversations ADD COLUMN IF NOT EXISTS last_ai_reply_at timestamptz;
ALTER TABLE public.yteem_conversations ADD COLUMN IF NOT EXISTS ai_generation_nonce bigint NOT NULL DEFAULT 0;

-- Guard trigger: prevent non-admin users from modifying AI control columns directly via REST
CREATE OR REPLACE FUNCTION public.yteem_guard_conversation_ai_fields()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
BEGIN
    -- Allow SECURITY DEFINER RPCs (current_user = postgres/service) and verified Admin sessions
    IF current_setting('yteem.bypass_ai_guard', true) = 'true' OR public.yteem_session_is_admin() THEN
        RETURN NEW;
    END IF;

    IF TG_OP = 'UPDATE' THEN
        IF NEW.ai_enabled IS DISTINCT FROM OLD.ai_enabled
            OR NEW.ai_mode IS DISTINCT FROM OLD.ai_mode
            OR NEW.ai_updated_by IS DISTINCT FROM OLD.ai_updated_by
            OR NEW.ai_generation_nonce IS DISTINCT FROM OLD.ai_generation_nonce THEN
            RAISE EXCEPTION 'Only authorized Admin accounts can change AI chat settings.';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_yteem_guard_conv_ai ON public.yteem_conversations;
CREATE TRIGGER trg_yteem_guard_conv_ai
    BEFORE UPDATE ON public.yteem_conversations
    FOR EACH ROW
    EXECUTE FUNCTION public.yteem_guard_conversation_ai_fields();

-- 3. Unified Boss Communication Requests Table
CREATE TABLE IF NOT EXISTS public.yteem_boss_requests (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_code text NOT NULL,
    member_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_code text NOT NULL,
    member_name text NOT NULL,
    member_phone text NOT NULL DEFAULT '',
    request_type text NOT NULL CHECK (request_type IN (
        'DIRECT_CHAT', 'MEETING', 'VOICE_CALL', 'COMPLAINT',
        'SUGGESTION', 'PERSONAL_HELP', 'BUSINESS_PROPOSAL', 'IMPORTANT_ISSUE'
    )),
    category text NOT NULL DEFAULT '',
    description text NOT NULL,
    related_ref_id text,
    attachment_data text,
    status text NOT NULL DEFAULT 'pending' CHECK (status IN (
        'pending', 'waiting_for_boss', 'confirmed', 'accepted', 'under_review',
        'resolved', 'completed', 'rejected', 'declined', 'implemented', 'cancelled'
    )),
    scheduled_start_at timestamptz,
    scheduled_end_at timestamptz,
    meeting_duration_mins integer NOT NULL DEFAULT 15,
    meeting_buffer_mins integer NOT NULL DEFAULT 5,
    dedupe_key text,
    admin_reply text,
    internal_notes text,
    handled_by_uid text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_yteem_boss_req_member ON public.yteem_boss_requests (member_uid, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_yteem_boss_req_type_status ON public.yteem_boss_requests (request_type, status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_yteem_boss_req_meeting_slot ON public.yteem_boss_requests (scheduled_start_at, scheduled_end_at)
    WHERE request_type = 'MEETING' AND status = 'confirmed';

-- 4. Trusted Server-Timestamp Communication History Table
CREATE TABLE IF NOT EXISTS public.yteem_comm_history (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    member_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_code text NOT NULL DEFAULT '',
    member_name text NOT NULL DEFAULT '',
    request_id uuid REFERENCES public.yteem_boss_requests(id) ON DELETE SET NULL,
    event_type text NOT NULL,
    actor_role text NOT NULL DEFAULT 'MEMBER',
    summary text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_yteem_comm_hist_created ON public.yteem_comm_history (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_yteem_comm_hist_member ON public.yteem_comm_history (member_uid, created_at DESC);

-- 5. Strict RLS on New Tables
ALTER TABLE public.yteem_boss_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_comm_history ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "boss_requests_admin_read" ON public.yteem_boss_requests;
CREATE POLICY "boss_requests_admin_read" ON public.yteem_boss_requests FOR SELECT
    USING (public.yteem_session_is_admin());

DROP POLICY IF EXISTS "comm_history_self_or_admin_read" ON public.yteem_comm_history;
CREATE POLICY "comm_history_self_or_admin_read" ON public.yteem_comm_history FOR SELECT
    USING (member_uid = public.yteem_session_uid() OR public.yteem_session_is_admin());

-- Helper: Notify all Admin users without duplicate notifications for the same ref_id + type
CREATE OR REPLACE FUNCTION public.yteem_notify_admins_deduped(
    p_type text,
    p_title text,
    p_body text,
    p_ref_id text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
BEGIN
    INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id, read)
    SELECT u.uid, p_type, left(p_title, 120), left(p_body, 450), p_ref_id, false
    FROM public.yteem_users u
    WHERE u.role = 'ADMIN'
      AND NOT EXISTS (
          SELECT 1 FROM public.yteem_notifications n
          WHERE n.member_uid = u.uid
            AND n.type = p_type
            AND n.ref_id = p_ref_id
      );
END;
$$;

-- 6. Admin Per-User AI ON/OFF & Manual Takeover RPC
CREATE OR REPLACE FUNCTION public.yteem_admin_set_user_ai(
    p_member_uid text,
    p_ai_enabled boolean,
    p_ai_mode text DEFAULT NULL,
    p_handoff_status text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_admin_uid text;
    v_member record;
    v_mode text;
    v_handoff text;
    v_nonce bigint;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required to change AI settings.';
    END IF;
    v_admin_uid := public.yteem_session_uid();

    SELECT uid, member_code, full_name, photo_url INTO v_member
    FROM public.yteem_users WHERE uid = p_member_uid;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Member not found.';
    END IF;

    v_mode := CASE
        WHEN p_ai_mode IS NOT NULL AND lower(p_ai_mode) IN ('automatic', 'human') THEN lower(p_ai_mode)
        WHEN p_ai_enabled THEN 'automatic'
        ELSE 'human'
    END;

    v_handoff := CASE
        WHEN p_handoff_status IS NOT NULL AND lower(p_handoff_status) IN ('none', 'requested', 'in_progress', 'resolved')
            THEN lower(p_handoff_status)
        WHEN p_ai_enabled THEN 'resolved'
        ELSE 'in_progress'
    END;

    PERFORM set_config('yteem.bypass_ai_guard', 'true', true);

    INSERT INTO public.yteem_conversations (
        member_uid, member_code, member_name, member_photo_url,
        ai_enabled, ai_mode, handoff_status, ai_updated_by, ai_updated_at, ai_generation_nonce, updated_at
    ) VALUES (
        v_member.uid, v_member.member_code, v_member.full_name, v_member.photo_url,
        p_ai_enabled, v_mode, v_handoff, v_admin_uid, now(), 1, now()
    )
    ON CONFLICT (member_uid) DO UPDATE SET
        ai_enabled = p_ai_enabled,
        ai_mode = v_mode,
        handoff_status = v_handoff,
        ai_updated_by = v_admin_uid,
        ai_updated_at = now(),
        ai_generation_nonce = public.yteem_conversations.ai_generation_nonce + 1,
        updated_at = now()
    RETURNING ai_generation_nonce INTO v_nonce;

    INSERT INTO public.yteem_comm_history (member_uid, member_code, member_name, event_type, actor_role, summary)
    VALUES (
        v_member.uid, v_member.member_code, v_member.full_name,
        CASE WHEN p_ai_enabled THEN 'AI_RESUMED' ELSE 'MANUAL_TAKEOVER' END,
        'ADMIN',
        CASE WHEN p_ai_enabled THEN 'Admin enabled Yteem Helper AI (automatic mode)'
             ELSE 'Admin disabled AI / manual takeover active' END
    );

    RETURN jsonb_build_object(
        'ai_enabled', p_ai_enabled,
        'ai_mode', v_mode,
        'handoff_status', v_handoff,
        'ai_generation_nonce', v_nonce
    );
END;
$$;

-- 7. Atomic Chat Message Send RPC (returns authoritative server ai_allowed + nonce; Admin send auto-pauses AI)
CREATE OR REPLACE FUNCTION public.yteem_send_chat_message(
    p_target_member_uid text,
    p_text text,
    p_attachment_type text DEFAULT 'NONE',
    p_attachment_name text DEFAULT NULL,
    p_attachment_data text DEFAULT NULL,
    p_reply_to_id text DEFAULT NULL,
    p_reply_to_snippet text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_is_admin boolean;
    v_sender record;
    v_target record;
    v_clean_text text;
    v_att_type text;
    v_preview text;
    v_sender_role text;
    v_msg_id uuid;
    v_ai_enabled boolean;
    v_ai_mode text;
    v_nonce bigint;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_uid := public.yteem_session_uid();
    v_is_admin := public.yteem_session_is_admin();

    IF NOT v_is_admin AND p_target_member_uid <> v_uid THEN
        RAISE EXCEPTION 'Not authorized to access this chat.';
    END IF;

    v_clean_text := left(trim(coalesce(p_text, '')), 3000);
    v_att_type := upper(coalesce(nullif(trim(p_attachment_type), ''), 'NONE'));
    IF length(v_clean_text) = 0 AND v_att_type = 'NONE' THEN
        RAISE EXCEPTION 'Message or attachment is required.';
    END IF;

    SELECT uid, member_code, full_name, photo_url INTO v_sender FROM public.yteem_users WHERE uid = v_uid;
    SELECT uid, member_code, full_name, photo_url INTO v_target FROM public.yteem_users WHERE uid = p_target_member_uid;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target member not found.';
    END IF;

    v_sender_role := CASE WHEN v_is_admin THEN 'ADMIN' ELSE 'MEMBER' END;
    v_preview := CASE
        WHEN length(v_clean_text) > 0 THEN left(v_clean_text, 120)
        WHEN v_att_type = 'DOCUMENT' THEN 'Document: ' || coalesce(p_attachment_name, 'File')
        WHEN v_att_type = 'SCREENSHOT' THEN 'Sent a screenshot'
        ELSE 'Sent a photo'
    END;

    PERFORM set_config('yteem.bypass_ai_guard', 'true', true);

    -- Upsert conversation atomically; Admin manual message pauses AI & bumps nonce immediately
    INSERT INTO public.yteem_conversations (
        member_uid, member_code, member_name, member_photo_url,
        last_message, last_sender_role, unread_by_admin, unread_by_member,
        ai_enabled, ai_mode, handoff_status, ai_updated_by, ai_updated_at, ai_generation_nonce, updated_at
    ) VALUES (
        v_target.uid, v_target.member_code, v_target.full_name, v_target.photo_url,
        v_preview, v_sender_role,
        CASE WHEN v_is_admin THEN 0 ELSE 1 END,
        CASE WHEN v_is_admin THEN 1 ELSE 0 END,
        CASE WHEN v_is_admin THEN false ELSE true END,
        CASE WHEN v_is_admin THEN 'human' ELSE 'automatic' END,
        CASE WHEN v_is_admin THEN 'in_progress' ELSE 'none' END,
        CASE WHEN v_is_admin THEN v_uid ELSE NULL END,
        CASE WHEN v_is_admin THEN now() ELSE NULL END,
        1,
        now()
    )
    ON CONFLICT (member_uid) DO UPDATE SET
        member_name = v_target.full_name,
        member_photo_url = coalesce(v_target.photo_url, public.yteem_conversations.member_photo_url),
        last_message = v_preview,
        last_sender_role = v_sender_role,
        unread_by_admin = CASE WHEN v_is_admin THEN 0 ELSE public.yteem_conversations.unread_by_admin + 1 END,
        unread_by_member = CASE WHEN v_is_admin THEN public.yteem_conversations.unread_by_member + 1 ELSE 0 END,
        ai_enabled = CASE WHEN v_is_admin THEN false ELSE public.yteem_conversations.ai_enabled END,
        ai_mode = CASE WHEN v_is_admin THEN 'human' ELSE public.yteem_conversations.ai_mode END,
        handoff_status = CASE WHEN v_is_admin THEN 'in_progress' ELSE public.yteem_conversations.handoff_status END,
        ai_updated_by = CASE WHEN v_is_admin THEN v_uid ELSE public.yteem_conversations.ai_updated_by END,
        ai_updated_at = CASE WHEN v_is_admin THEN now() ELSE public.yteem_conversations.ai_updated_at END,
        ai_generation_nonce = public.yteem_conversations.ai_generation_nonce + 1,
        updated_at = now()
    RETURNING ai_enabled, ai_mode, ai_generation_nonce INTO v_ai_enabled, v_ai_mode, v_nonce;

    INSERT INTO public.yteem_messages (
        member_uid, sender_uid, sender_name, sender_role, text,
        attachment_type, attachment_name, attachment_data, reply_to_id, reply_to_snippet, seen, pinned
    ) VALUES (
        v_target.uid, v_uid, coalesce(nullif(v_sender.full_name, ''), 'Member'), v_sender_role, v_clean_text,
        v_att_type, left(p_attachment_name, 200), p_attachment_data, p_reply_to_id, left(p_reply_to_snippet, 140), false, false
    ) RETURNING id INTO v_msg_id;

    IF v_is_admin AND v_target.uid <> v_uid THEN
        INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id, read)
        VALUES (v_target.uid, 'ADMIN_MESSAGE', 'New Message from Boss', v_preview, v_msg_id::text, false);

        INSERT INTO public.yteem_comm_history (member_uid, member_code, member_name, event_type, actor_role, summary)
        VALUES (v_target.uid, v_target.member_code, v_target.full_name, 'ADMIN_REPLY', 'ADMIN', left(v_preview, 180));
    END IF;

    RETURN jsonb_build_object(
        'message_id', v_msg_id,
        'ai_allowed', (NOT v_is_admin AND v_ai_enabled = true AND v_ai_mode = 'automatic'),
        'ai_generation_nonce', v_nonce
    );
END;
$$;

-- 8. Server-Enforced AI Reply Commit RPC (blocks stale/disabled/takeover race replies!)
CREATE OR REPLACE FUNCTION public.yteem_post_ai_reply(
    p_member_uid text,
    p_reply_text text,
    p_expected_nonce bigint
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_conv record;
    v_clean text;
    v_msg_id uuid;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_uid := public.yteem_session_uid();
    IF p_member_uid <> v_uid AND NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Not authorized.';
    END IF;

    v_clean := left(trim(coalesce(p_reply_text, '')), 3000);
    IF length(v_clean) = 0 THEN
        RETURN jsonb_build_object('committed', false, 'reason', 'empty_reply');
    END IF;

    -- Lock conversation row to eliminate race conditions with simultaneous Admin toggle or takeover
    SELECT * INTO v_conv FROM public.yteem_conversations WHERE member_uid = p_member_uid FOR UPDATE;
    IF NOT FOUND THEN
        RETURN jsonb_build_object('committed', false, 'reason', 'conversation_missing');
    END IF;

    IF v_conv.ai_enabled IS DISTINCT FROM true OR v_conv.ai_mode <> 'automatic' THEN
        RETURN jsonb_build_object('committed', false, 'reason', 'ai_disabled_or_human_takeover');
    END IF;

    IF v_conv.ai_generation_nonce <> p_expected_nonce THEN
        RETURN jsonb_build_object('committed', false, 'reason', 'stale_nonce');
    END IF;

    PERFORM set_config('yteem.bypass_ai_guard', 'true', true);

    INSERT INTO public.yteem_messages (
        member_uid, sender_uid, sender_name, sender_role, text, attachment_type, seen, pinned
    ) VALUES (
        p_member_uid, p_member_uid, 'Yteem Helper', 'AI', v_clean, 'NONE', true, false
    ) RETURNING id INTO v_msg_id;

    UPDATE public.yteem_conversations
    SET last_message = left(v_clean, 120),
        last_sender_role = 'AI',
        last_ai_reply_at = now(),
        updated_at = now()
    WHERE member_uid = p_member_uid;

    INSERT INTO public.yteem_comm_history (member_uid, member_code, member_name, event_type, actor_role, summary)
    VALUES (v_conv.member_uid, v_conv.member_code, v_conv.member_name, 'AI_REPLY', 'AI', left(v_clean, 180));

    RETURN jsonb_build_object('committed', true, 'message_id', v_msg_id);
END;
$$;

-- 9. Safe Member Read RPC (strips private internal_notes!)
CREATE OR REPLACE FUNCTION public.yteem_get_my_boss_requests()
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_rows jsonb;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_uid := public.yteem_session_uid();

    SELECT coalesce(jsonb_agg(
        jsonb_build_object(
            'id', r.id,
            'request_code', r.request_code,
            'member_uid', r.member_uid,
            'member_code', r.member_code,
            'member_name', r.member_name,
            'member_phone', r.member_phone,
            'request_type', r.request_type,
            'category', r.category,
            'description', r.description,
            'related_ref_id', r.related_ref_id,
            'attachment_data', r.attachment_data,
            'status', r.status,
            'scheduled_start_at', r.scheduled_start_at,
            'scheduled_end_at', r.scheduled_end_at,
            'meeting_duration_mins', r.meeting_duration_mins,
            'meeting_buffer_mins', r.meeting_buffer_mins,
            'admin_reply', r.admin_reply,
            'created_at', r.created_at,
            'updated_at', r.updated_at
        ) ORDER BY r.created_at DESC
    ), '[]'::jsonb)
    INTO v_rows
    FROM public.yteem_boss_requests r
    WHERE r.member_uid = v_uid;

    RETURN v_rows;
END;
$$;

-- 10. Create Boss Communication Request RPC (Direct Chat, Voice Call, Complaint, Suggestion, Personal Help, Business Proposal, Important Issue)
CREATE OR REPLACE FUNCTION public.yteem_create_boss_request(
    p_request_type text,
    p_category text DEFAULT '',
    p_description text DEFAULT '',
    p_related_ref_id text DEFAULT NULL,
    p_attachment_data text DEFAULT NULL,
    p_preferred_time timestamptz DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_user record;
    v_settings record;
    v_type text;
    v_cat text;
    v_desc text;
    v_dedupe text;
    v_prefix text;
    v_code text;
    v_status text;
    v_req_id uuid;
    v_notif_title text;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_uid := public.yteem_session_uid();

    v_type := upper(trim(coalesce(p_request_type, '')));
    IF v_type NOT IN (
        'DIRECT_CHAT', 'VOICE_CALL', 'COMPLAINT', 'SUGGESTION',
        'PERSONAL_HELP', 'BUSINESS_PROPOSAL', 'IMPORTANT_ISSUE'
    ) THEN
        RAISE EXCEPTION 'Invalid request type.';
    END IF;

    v_desc := left(trim(coalesce(p_description, '')), 2000);
    IF length(v_desc) < 4 THEN
        RAISE EXCEPTION 'Please provide a brief explanation (at least 4 characters).';
    END IF;

    SELECT * INTO v_settings FROM public.yteem_settings WHERE id = 'global';
    IF v_type = 'VOICE_CALL' AND coalesce(v_settings.boss_calls_enabled, true) = false THEN
        RAISE EXCEPTION 'Voice call requests are currently paused by Boss. Please use Direct Chat or Book a Meeting.';
    END IF;

    SELECT uid, member_code, full_name, coalesce(phone_number, '') AS phone_number, photo_url
    INTO v_user FROM public.yteem_users WHERE uid = v_uid;

    v_cat := left(trim(coalesce(p_category, '')), 100);
    v_dedupe := md5(v_uid || '|' || v_type || '|' || lower(v_cat) || '|' || lower(left(v_desc, 160)));

    -- Prevent duplicate submission within 10 minutes
    IF EXISTS (
        SELECT 1 FROM public.yteem_boss_requests
        WHERE member_uid = v_uid
          AND dedupe_key = v_dedupe
          AND status NOT IN ('resolved', 'completed', 'rejected', 'declined', 'cancelled')
          AND created_at > now() - interval '10 minutes'
    ) THEN
        RAISE EXCEPTION 'This request was already submitted recently.';
    END IF;

    v_prefix := CASE v_type
        WHEN 'DIRECT_CHAT' THEN 'CHAT'
        WHEN 'VOICE_CALL' THEN 'CALL'
        WHEN 'COMPLAINT' THEN 'CMP'
        WHEN 'SUGGESTION' THEN 'SUG'
        WHEN 'BUSINESS_PROPOSAL' THEN 'BIZ'
        WHEN 'IMPORTANT_ISSUE' THEN 'IMP'
        ELSE 'HLP'
    END;
    v_code := v_prefix || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');
    v_status := CASE
        WHEN v_type IN ('DIRECT_CHAT', 'VOICE_CALL', 'PERSONAL_HELP', 'IMPORTANT_ISSUE') THEN 'waiting_for_boss'
        ELSE 'pending'
    END;

    INSERT INTO public.yteem_boss_requests (
        request_code, member_uid, member_code, member_name, member_phone,
        request_type, category, description, related_ref_id, attachment_data,
        status, scheduled_start_at, dedupe_key
    ) VALUES (
        v_code, v_uid, v_user.member_code, v_user.full_name, v_user.phone_number,
        v_type, v_cat, v_desc, left(p_related_ref_id, 80), p_attachment_data,
        v_status, p_preferred_time, v_dedupe
    ) RETURNING id INTO v_req_id;

    -- Mark conversation as needing human support for direct communication / urgent issues
    IF v_type IN ('DIRECT_CHAT', 'VOICE_CALL', 'PERSONAL_HELP', 'IMPORTANT_ISSUE') THEN
        PERFORM set_config('yteem.bypass_ai_guard', 'true', true);
        INSERT INTO public.yteem_conversations (
            member_uid, member_code, member_name, member_photo_url,
            handoff_status, updated_at
        ) VALUES (
            v_uid, v_user.member_code, v_user.full_name, v_user.photo_url,
            'requested', now()
        )
        ON CONFLICT (member_uid) DO UPDATE SET
            handoff_status = CASE
                WHEN public.yteem_conversations.handoff_status = 'in_progress' THEN 'in_progress'
                ELSE 'requested'
            END,
            updated_at = now();
    END IF;

    v_notif_title := CASE v_type
        WHEN 'DIRECT_CHAT' THEN 'Direct Boss Chat Request'
        WHEN 'VOICE_CALL' THEN 'New Voice Call Request'
        WHEN 'COMPLAINT' THEN 'New Complaint Submitted'
        WHEN 'SUGGESTION' THEN 'New User Suggestion'
        WHEN 'BUSINESS_PROPOSAL' THEN 'New Business Proposal'
        WHEN 'IMPORTANT_ISSUE' THEN 'Important Issue Reported'
        ELSE 'Personal Help Request'
    END;

    PERFORM public.yteem_notify_admins_deduped(
        'BOSS_REQUEST',
        v_notif_title || ' (' || v_code || ')',
        v_user.full_name || ' (' || v_user.member_code || '): ' || left(v_desc, 220),
        v_req_id::text
    );

    INSERT INTO public.yteem_comm_history (member_uid, member_code, member_name, request_id, event_type, actor_role, summary)
    VALUES (v_uid, v_user.member_code, v_user.full_name, v_req_id, 'REQUEST_CREATED', 'MEMBER', v_type || ' (' || v_code || '): ' || left(v_desc, 160));

    RETURN jsonb_build_object(
        'id', v_req_id,
        'request_code', v_code,
        'status', v_status
    );
END;
$$;

-- 11. Available Meeting Slots RPC (Asia/Kolkata, respects Boss start/end/duration/buffer + confirmed meetings)
CREATE OR REPLACE FUNCTION public.yteem_get_available_meeting_slots(
    p_date_ist text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_settings record;
    v_tz text;
    v_date date;
    v_start_t time;
    v_end_t time;
    v_dur integer;
    v_buf integer;
    v_cursor timestamptz;
    v_window_end timestamptz;
    v_slot_end timestamptz;
    v_slots jsonb := '[]'::jsonb;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;

    SELECT * INTO v_settings FROM public.yteem_settings WHERE id = 'global';
    v_tz := coalesce(nullif(v_settings.boss_timezone, ''), 'Asia/Kolkata');
    v_start_t := coalesce(nullif(v_settings.boss_meeting_start_time, ''), '10:10')::time;
    v_end_t := coalesce(nullif(v_settings.boss_meeting_end_time, ''), '16:00')::time;
    v_dur := greatest(5, least(120, coalesce(v_settings.boss_meeting_duration_mins, 15)));
    v_buf := greatest(0, least(60, coalesce(v_settings.boss_meeting_buffer_mins, 5)));

    v_date := CASE
        WHEN p_date_ist IS NOT NULL AND p_date_ist ~ '^[0-9]{4}-[0-9]{2}-[0-9]{2}$' THEN p_date_ist::date
        ELSE (now() AT TIME ZONE v_tz)::date
    END;

    v_cursor := (v_date::text || ' ' || v_start_t::text)::timestamp AT TIME ZONE v_tz;
    v_window_end := (v_date::text || ' ' || v_end_t::text)::timestamp AT TIME ZONE v_tz;

    WHILE v_cursor + make_interval(mins => v_dur) <= v_window_end LOOP
        v_slot_end := v_cursor + make_interval(mins => v_dur);
        IF v_cursor > now() + interval '1 minute' AND NOT EXISTS (
            SELECT 1 FROM public.yteem_boss_requests r
            WHERE r.request_type = 'MEETING'
              AND r.status = 'confirmed'
              AND r.scheduled_start_at IS NOT NULL
              AND r.scheduled_end_at IS NOT NULL
              AND r.scheduled_start_at < (v_slot_end + make_interval(mins => v_buf))
              AND (r.scheduled_end_at + make_interval(mins => coalesce(r.meeting_buffer_mins, v_buf))) > v_cursor
        ) THEN
            v_slots := v_slots || jsonb_build_object(
                'start_iso', to_char(v_cursor AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"'),
                'end_iso', to_char(v_slot_end AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"'),
                'display_label', to_char(v_cursor AT TIME ZONE v_tz, 'HH12:MI AM') || ' – ' || to_char(v_slot_end AT TIME ZONE v_tz, 'HH12:MI AM')
            );
        END IF;
        v_cursor := v_cursor + make_interval(mins => v_dur + v_buf);
    END LOOP;

    RETURN v_slots;
END;
$$;

-- 12. Atomic Automatic Meeting Booking RPC (advisory-locked against double booking!)
CREATE OR REPLACE FUNCTION public.yteem_book_boss_meeting(
    p_reason text,
    p_preferred_start timestamptz,
    p_related_ref_id text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_user record;
    v_settings record;
    v_tz text;
    v_start_t time;
    v_end_t time;
    v_dur integer;
    v_buf integer;
    v_local_date date;
    v_window_start timestamptz;
    v_window_end timestamptz;
    v_slot_end timestamptz;
    v_clean_reason text;
    v_code text;
    v_req_id uuid;
    v_suggestions jsonb;
    v_ist_label text;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_uid := public.yteem_session_uid();

    v_clean_reason := left(trim(coalesce(p_reason, '')), 1500);
    IF length(v_clean_reason) < 3 THEN
        RAISE EXCEPTION 'Please enter the meeting reason.';
    END IF;
    IF p_preferred_start IS NULL THEN
        RAISE EXCEPTION 'Please choose a meeting time.';
    END IF;

    -- Serialize concurrent meeting bookings atomically to guarantee zero double bookings
    PERFORM pg_advisory_xact_lock(77889911);

    SELECT * INTO v_settings FROM public.yteem_settings WHERE id = 'global';
    v_tz := coalesce(nullif(v_settings.boss_timezone, ''), 'Asia/Kolkata');
    v_start_t := coalesce(nullif(v_settings.boss_meeting_start_time, ''), '10:10')::time;
    v_end_t := coalesce(nullif(v_settings.boss_meeting_end_time, ''), '16:00')::time;
    v_dur := greatest(5, least(120, coalesce(v_settings.boss_meeting_duration_mins, 15)));
    v_buf := greatest(0, least(60, coalesce(v_settings.boss_meeting_buffer_mins, 5)));

    v_local_date := (p_preferred_start AT TIME ZONE v_tz)::date;
    v_window_start := (v_local_date::text || ' ' || v_start_t::text)::timestamp AT TIME ZONE v_tz;
    v_window_end := (v_local_date::text || ' ' || v_end_t::text)::timestamp AT TIME ZONE v_tz;
    v_slot_end := p_preferred_start + make_interval(mins => v_dur);

    IF p_preferred_start <= now() THEN
        v_suggestions := public.yteem_get_available_meeting_slots(to_char((now() AT TIME ZONE v_tz)::date, 'YYYY-MM-DD'));
        RETURN jsonb_build_object(
            'booked', false,
            'message', 'Please choose an upcoming time slot.',
            'suggested_slots', v_suggestions
        );
    END IF;

    IF p_preferred_start < v_window_start OR v_slot_end > v_window_end THEN
        v_suggestions := public.yteem_get_available_meeting_slots(to_char(v_local_date, 'YYYY-MM-DD'));
        RETURN jsonb_build_object(
            'booked', false,
            'message', 'Meetings are available between ' || to_char(v_start_t, 'HH12:MI AM') || ' and ' || to_char(v_end_t, 'HH12:MI AM') || ' IST.',
            'suggested_slots', v_suggestions
        );
    END IF;

    -- Overlap check including meeting duration and buffer
    IF EXISTS (
        SELECT 1 FROM public.yteem_boss_requests r
        WHERE r.request_type = 'MEETING'
          AND r.status = 'confirmed'
          AND r.scheduled_start_at IS NOT NULL
          AND r.scheduled_end_at IS NOT NULL
          AND r.scheduled_start_at < (v_slot_end + make_interval(mins => v_buf))
          AND (r.scheduled_end_at + make_interval(mins => coalesce(r.meeting_buffer_mins, v_buf))) > p_preferred_start
    ) THEN
        v_suggestions := public.yteem_get_available_meeting_slots(to_char(v_local_date, 'YYYY-MM-DD'));
        RETURN jsonb_build_object(
            'booked', false,
            'message', 'That slot is already booked. Please choose one of the nearby available times.',
            'suggested_slots', v_suggestions
        );
    END IF;

    SELECT uid, member_code, full_name, coalesce(phone_number, '') AS phone_number
    INTO v_user FROM public.yteem_users WHERE uid = v_uid;

    v_code := 'MTG' || lpad(((1000 + floor(random() * 8999)::int)::text), 4, '0');
    INSERT INTO public.yteem_boss_requests (
        request_code, member_uid, member_code, member_name, member_phone,
        request_type, category, description, related_ref_id,
        status, scheduled_start_at, scheduled_end_at, meeting_duration_mins, meeting_buffer_mins
    ) VALUES (
        v_code, v_uid, v_user.member_code, v_user.full_name, v_user.phone_number,
        'MEETING', 'Boss Meeting', v_clean_reason, left(p_related_ref_id, 80),
        'confirmed', p_preferred_start, v_slot_end, v_dur, v_buf
    ) RETURNING id INTO v_req_id;

    v_ist_label := to_char(p_preferred_start AT TIME ZONE v_tz, 'DD Mon, HH12:MI AM') || ' – ' || to_char(v_slot_end AT TIME ZONE v_tz, 'HH12:MI AM') || ' IST';

    PERFORM public.yteem_notify_admins_deduped(
        'BOSS_MEETING',
        'Meeting Confirmed (' || v_code || ')',
        v_user.full_name || ' (' || v_user.member_code || ') · ' || v_ist_label || ' · ' || left(v_clean_reason, 160),
        v_req_id::text
    );

    INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id, read)
    VALUES (v_uid, 'BOSS_MEETING', 'Meeting Confirmed (' || v_code || ')', v_ist_label, v_req_id::text, false);

    INSERT INTO public.yteem_comm_history (member_uid, member_code, member_name, request_id, event_type, actor_role, summary)
    VALUES (v_uid, v_user.member_code, v_user.full_name, v_req_id, 'MEETING_BOOKED', 'MEMBER', v_code || ' booked for ' || v_ist_label);

    RETURN jsonb_build_object(
        'booked', true,
        'id', v_req_id,
        'request_code', v_code,
        'scheduled_start_iso', to_char(p_preferred_start AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"'),
        'scheduled_end_iso', to_char(v_slot_end AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"'),
        'message', 'Meeting confirmed for ' || v_ist_label
    );
END;
$$;

-- 13. Admin Update Boss Request RPC (status, user reply, private internal notes, reschedule)
CREATE OR REPLACE FUNCTION public.yteem_admin_update_boss_request(
    p_request_id uuid,
    p_status text,
    p_admin_reply text DEFAULT NULL,
    p_internal_notes text DEFAULT NULL,
    p_rescheduled_start timestamptz DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_admin_uid text;
    v_req record;
    v_status text;
    v_new_start timestamptz;
    v_new_end timestamptz;
    v_dur integer;
    v_buf integer;
    v_reply text;
    v_notes text;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required.';
    END IF;
    v_admin_uid := public.yteem_session_uid();

    SELECT * INTO v_req FROM public.yteem_boss_requests WHERE id = p_request_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Request not found.';
    END IF;

    v_status := lower(trim(coalesce(p_status, v_req.status)));
    IF v_status NOT IN (
        'pending', 'waiting_for_boss', 'confirmed', 'accepted', 'under_review',
        'resolved', 'completed', 'rejected', 'declined', 'implemented', 'cancelled'
    ) THEN
        RAISE EXCEPTION 'Invalid status.';
    END IF;

    v_dur := greatest(5, coalesce(v_req.meeting_duration_mins, 15));
    v_buf := greatest(0, coalesce(v_req.meeting_buffer_mins, 5));
    v_new_start := coalesce(p_rescheduled_start, v_req.scheduled_start_at);
    v_new_end := CASE
        WHEN p_rescheduled_start IS NOT NULL THEN p_rescheduled_start + make_interval(mins => v_dur)
        ELSE v_req.scheduled_end_at
    END;

    IF p_rescheduled_start IS NOT NULL AND v_req.request_type = 'MEETING' AND v_status = 'confirmed' THEN
        PERFORM pg_advisory_xact_lock(77889911);
        IF EXISTS (
            SELECT 1 FROM public.yteem_boss_requests r
            WHERE r.id <> p_request_id
              AND r.request_type = 'MEETING'
              AND r.status = 'confirmed'
              AND r.scheduled_start_at IS NOT NULL
              AND r.scheduled_end_at IS NOT NULL
              AND r.scheduled_start_at < (v_new_end + make_interval(mins => v_buf))
              AND (r.scheduled_end_at + make_interval(mins => coalesce(r.meeting_buffer_mins, v_buf))) > v_new_start
        ) THEN
            RAISE EXCEPTION 'Selected reschedule slot conflicts with another confirmed meeting.';
        END IF;
    END IF;

    v_reply := CASE WHEN p_admin_reply IS NOT NULL THEN left(trim(p_admin_reply), 1500) ELSE v_req.admin_reply END;
    v_notes := CASE WHEN p_internal_notes IS NOT NULL THEN left(trim(p_internal_notes), 2000) ELSE v_req.internal_notes END;

    UPDATE public.yteem_boss_requests
    SET status = v_status,
        admin_reply = nullif(v_reply, ''),
        internal_notes = nullif(v_notes, ''),
        scheduled_start_at = v_new_start,
        scheduled_end_at = v_new_end,
        handled_by_uid = v_admin_uid,
        updated_at = now()
    WHERE id = p_request_id;

    -- Notify member about status update (NEVER include private internal_notes!)
    INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id, read)
    VALUES (
        v_req.member_uid,
        'BOSS_REQUEST_UPDATE',
        v_req.request_code || ' · ' || upper(replace(v_status, '_', ' ')),
        coalesce(nullif(v_reply, ''), 'Your request status was updated to ' || replace(v_status, '_', ' ')),
        v_req.id::text,
        false
    );

    INSERT INTO public.yteem_comm_history (member_uid, member_code, member_name, request_id, event_type, actor_role, summary)
    VALUES (
        v_req.member_uid, v_req.member_code, v_req.member_name, v_req.id,
        CASE WHEN p_rescheduled_start IS NOT NULL THEN 'MEETING_RESCHEDULED' ELSE 'STATUS_CHANGED' END,
        'ADMIN',
        v_req.request_code || ' -> ' || v_status || coalesce(' · ' || left(nullif(v_reply, ''), 120), '')
    );
END;
$$;

-- 14. Admin Boss Availability Settings RPC
CREATE OR REPLACE FUNCTION public.yteem_admin_update_boss_availability(
    p_start_time text,
    p_end_time text,
    p_duration_mins integer,
    p_buffer_mins integer,
    p_calls_enabled boolean
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_start time;
    v_end time;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Admin access required.';
    END IF;
    v_start := p_start_time::time;
    v_end := p_end_time::time;
    IF v_end <= v_start THEN
        RAISE EXCEPTION 'End time must be after start time.';
    END IF;
    IF p_duration_mins < 5 OR p_duration_mins > 120 THEN
        RAISE EXCEPTION 'Duration must be between 5 and 120 minutes.';
    END IF;
    IF p_buffer_mins < 0 OR p_buffer_mins > 60 THEN
        RAISE EXCEPTION 'Buffer must be between 0 and 60 minutes.';
    END IF;

    UPDATE public.yteem_settings
    SET boss_meeting_start_time = to_char(v_start, 'HH24:MI'),
        boss_meeting_end_time = to_char(v_end, 'HH24:MI'),
        boss_meeting_duration_mins = p_duration_mins,
        boss_meeting_buffer_mins = p_buffer_mins,
        boss_calls_enabled = coalesce(p_calls_enabled, true),
        updated_at = now()
    WHERE id = 'global';
END;
$$;

GRANT EXECUTE ON FUNCTION public.yteem_admin_set_user_ai(text, boolean, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_send_chat_message(text, text, text, text, text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_post_ai_reply(text, text, bigint) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_get_my_boss_requests() TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_create_boss_request(text, text, text, text, text, timestamptz) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_get_available_meeting_slots(text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_book_boss_meeting(text, timestamptz, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_update_boss_request(uuid, text, text, text, timestamptz) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_update_boss_availability(text, text, integer, integer, boolean) TO anon, authenticated;

-- =====================================================================
-- SECTION 9: 12 ADVANCED AI FEATURES + COMPLETE ADMIN CONTROL CENTER
-- Strictly additive & idempotent. Preserves all existing data & users.
-- =====================================================================

-- 1. Extend existing tables safely
ALTER TABLE public.yteem_users
    ADD COLUMN IF NOT EXISTS preferred_language text NOT NULL DEFAULT 'auto',
    ADD COLUMN IF NOT EXISTS admin_role text NOT NULL DEFAULT 'MEMBER',
    ADD COLUMN IF NOT EXISTS last_active_at timestamptz;

-- Backfill existing ADMIN accounts to SUPER_ADMIN safely
UPDATE public.yteem_users
SET admin_role = 'SUPER_ADMIN'
WHERE upper(coalesce(role, 'MEMBER')) = 'ADMIN'
  AND upper(coalesce(admin_role, 'MEMBER')) NOT IN ('SUPER_ADMIN', 'SUPPORT_ADMIN', 'TASK_ADMIN', 'PAYMENT_ADMIN', 'ANALYTICS_ADMIN');

ALTER TABLE public.yteem_settings
    ADD COLUMN IF NOT EXISTS global_ai_enabled boolean NOT NULL DEFAULT true,
    ADD COLUMN IF NOT EXISTS default_new_user_ai_enabled boolean NOT NULL DEFAULT true,
    ADD COLUMN IF NOT EXISTS smart_reply_enabled boolean NOT NULL DEFAULT true,
    ADD COLUMN IF NOT EXISTS daily_report_time_ist text NOT NULL DEFAULT '21:00',
    ADD COLUMN IF NOT EXISTS alert_enabled_categories jsonb NOT NULL DEFAULT '["IMPORTANT","URGENT","PAYMENT_ISSUE","ACCOUNT_ISSUE","BOSS_COMMUNICATION","BUSINESS_PROPOSAL","COMPLAINT"]'::jsonb,
    ADD COLUMN IF NOT EXISTS followup_delay_hours integer NOT NULL DEFAULT 24,
    ADD COLUMN IF NOT EXISTS referral_commission_amount bigint NOT NULL DEFAULT 50;

ALTER TABLE public.yteem_conversations
    ADD COLUMN IF NOT EXISTS mood_signal text,
    ADD COLUMN IF NOT EXISTS conversation_category text,
    ADD COLUMN IF NOT EXISTS priority_level text,
    ADD COLUMN IF NOT EXISTS ai_short_summary text,
    ADD COLUMN IF NOT EXISTS last_ai_error text;

-- 2. Server-Enforced RBAC Helper
CREATE OR REPLACE FUNCTION public.yteem_session_admin_role()
RETURNS text
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_role text;
    v_admin_role text;
BEGIN
    IF NOT public.yteem_session_is_admin() THEN
        RETURN 'MEMBER';
    END IF;
    v_uid := public.yteem_session_uid();
    SELECT role, admin_role INTO v_role, v_admin_role
    FROM public.yteem_users WHERE uid = v_uid;

    IF upper(coalesce(v_role, 'MEMBER')) <> 'ADMIN' THEN
        RETURN 'MEMBER';
    END IF;

    v_admin_role := upper(trim(coalesce(v_admin_role, 'SUPER_ADMIN')));
    IF v_admin_role IN ('SUPER_ADMIN', 'SUPPORT_ADMIN', 'TASK_ADMIN', 'PAYMENT_ADMIN', 'ANALYTICS_ADMIN') THEN
        RETURN v_admin_role;
    END IF;
    RETURN 'SUPER_ADMIN';
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_has_permission(p_permission text)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_role text;
    v_perm text;
BEGIN
    v_role := public.yteem_session_admin_role();
    IF v_role = 'MEMBER' THEN RETURN false; END IF;
    IF v_role = 'SUPER_ADMIN' THEN RETURN true; END IF;

    v_perm := upper(trim(coalesce(p_permission, '')));
    CASE v_role
        WHEN 'SUPPORT_ADMIN' THEN
            RETURN v_perm IN (
                'VIEW_DASHBOARD', 'VIEW_USERS', 'VIEW_COMMUNICATION', 'MANAGE_COMMUNICATION',
                'VIEW_AI_CONTROL', 'MANAGE_AI_CONTROL', 'VIEW_ALERTS_SECURITY', 'MANAGE_ALERTS_SECURITY',
                'MANAGE_REMINDERS', 'MANAGE_KNOWLEDGE', 'USE_BOSS_AI_COMMANDS'
            );
        WHEN 'TASK_ADMIN' THEN
            RETURN v_perm IN (
                'VIEW_DASHBOARD', 'VIEW_USERS', 'VIEW_TASKS', 'MANAGE_TASKS',
                'VIEW_REPORTS_ANALYTICS', 'MANAGE_REMINDERS', 'USE_BOSS_AI_COMMANDS'
            );
        WHEN 'PAYMENT_ADMIN' THEN
            RETURN v_perm IN (
                'VIEW_DASHBOARD', 'VIEW_USERS', 'VIEW_FINANCE', 'MANAGE_FINANCE',
                'VIEW_REPORTS_ANALYTICS', 'MANAGE_REFERRALS', 'MANAGE_REMINDERS', 'USE_BOSS_AI_COMMANDS'
            );
        WHEN 'ANALYTICS_ADMIN' THEN
            RETURN v_perm IN (
                'VIEW_DASHBOARD', 'VIEW_USERS', 'VIEW_TASKS', 'VIEW_AI_CONTROL',
                'VIEW_REPORTS_ANALYTICS', 'MANAGE_REMINDERS', 'USE_BOSS_AI_COMMANDS'
            );
        ELSE
            RETURN false;
    END CASE;
END;
$$;

-- 3. New Control Center & AI Feature Tables

-- 3a. Daily Boss Reports
CREATE TABLE IF NOT EXISTS public.yteem_daily_reports (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    report_date text NOT NULL,
    period_label text NOT NULL DEFAULT 'Today',
    metrics_json text NOT NULL DEFAULT '{}',
    executive_summary text NOT NULL DEFAULT '',
    generated_by_uid text,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_yteem_daily_reports_date ON public.yteem_daily_reports (report_date DESC, created_at DESC);

-- 3b. Important Message Alerts (deduped per source_message_id)
CREATE TABLE IF NOT EXISTS public.yteem_ai_message_alerts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    source_message_id text NOT NULL UNIQUE,
    member_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_code text NOT NULL DEFAULT '',
    member_name text NOT NULL DEFAULT '',
    message_preview text NOT NULL DEFAULT '',
    category text NOT NULL DEFAULT 'IMPORTANT',
    priority text NOT NULL DEFAULT 'MEDIUM',
    mood_signal text,
    ai_summary text,
    reviewed boolean NOT NULL DEFAULT false,
    reviewed_by_uid text,
    reviewed_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_yteem_ai_msg_alerts_open ON public.yteem_ai_message_alerts (reviewed, created_at DESC);

-- 3c. Boss Personal Reminders
CREATE TABLE IF NOT EXISTS public.yteem_boss_reminders (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_by_uid text NOT NULL,
    title text NOT NULL,
    description text NOT NULL DEFAULT '',
    remind_at timestamptz NOT NULL,
    timezone text NOT NULL DEFAULT 'Asia/Kolkata',
    recurrence text NOT NULL DEFAULT 'NONE',
    status text NOT NULL DEFAULT 'PENDING',
    source_prompt text,
    linked_member_uid text,
    completed_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_yteem_boss_reminders_due ON public.yteem_boss_reminders (status, remind_at ASC);

-- 3d. Smart Knowledge Base + Version History
CREATE TABLE IF NOT EXISTS public.yteem_knowledge_base (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    title text NOT NULL,
    category text NOT NULL DEFAULT 'General',
    content text NOT NULL,
    status text NOT NULL DEFAULT 'DRAFT',
    version_number integer NOT NULL DEFAULT 1,
    has_conflict boolean NOT NULL DEFAULT false,
    conflict_note text,
    updated_by_uid text,
    updated_by_name text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_yteem_kb_status_cat ON public.yteem_knowledge_base (status, category, updated_at DESC);

CREATE TABLE IF NOT EXISTS public.yteem_knowledge_versions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    article_id uuid NOT NULL REFERENCES public.yteem_knowledge_base(id) ON DELETE CASCADE,
    version_number integer NOT NULL,
    title text NOT NULL,
    category text NOT NULL DEFAULT 'General',
    content text NOT NULL,
    status text NOT NULL DEFAULT 'DRAFT',
    edited_by_uid text,
    edited_by_name text,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_yteem_kb_versions_art ON public.yteem_knowledge_versions (article_id, version_number DESC);

-- 3e. Automatic Follow-Up Queue (deduped)
CREATE TABLE IF NOT EXISTS public.yteem_ai_followups (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    dedupe_key text NOT NULL UNIQUE,
    followup_type text NOT NULL DEFAULT 'SUPPORT',
    member_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_code text NOT NULL DEFAULT '',
    member_name text NOT NULL DEFAULT '',
    ref_id text,
    message text NOT NULL,
    scheduled_for timestamptz NOT NULL DEFAULT now(),
    status text NOT NULL DEFAULT 'SCHEDULED',
    sent_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_yteem_ai_followups_status ON public.yteem_ai_followups (status, scheduled_for ASC);

-- 3f. Suspicious Activity Alerts (Advisory ONLY — never auto-bans/freezes)
CREATE TABLE IF NOT EXISTS public.yteem_suspicious_alerts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    dedupe_key text NOT NULL UNIQUE,
    member_uid text NOT NULL REFERENCES public.yteem_users(uid) ON DELETE CASCADE,
    member_code text NOT NULL DEFAULT '',
    member_name text NOT NULL DEFAULT '',
    signal_type text NOT NULL DEFAULT 'DUPLICATE_LINK',
    severity text NOT NULL DEFAULT 'MEDIUM',
    summary text NOT NULL,
    evidence_json text NOT NULL DEFAULT '{}',
    status text NOT NULL DEFAULT 'OPEN',
    admin_notes text,
    reviewed_by_uid text,
    reviewed_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_yteem_suspicious_status ON public.yteem_suspicious_alerts (status, created_at DESC);

-- 3g. AI Monitoring Telemetry Logs
CREATE TABLE IF NOT EXISTS public.yteem_ai_telemetry_logs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    member_uid text,
    member_code text,
    feature_type text NOT NULL DEFAULT 'USER_CHAT',
    model_used text NOT NULL DEFAULT '',
    success boolean NOT NULL DEFAULT true,
    escalated boolean NOT NULL DEFAULT false,
    latency_ms bigint NOT NULL DEFAULT 0,
    detected_language text,
    error_message text,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_yteem_ai_telemetry_time ON public.yteem_ai_telemetry_logs (created_at DESC);

-- 3h. AI Action Manager Logs
CREATE TABLE IF NOT EXISTS public.yteem_ai_action_logs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    admin_uid text NOT NULL,
    admin_name text NOT NULL DEFAULT '',
    command_text text NOT NULL,
    action_type text NOT NULL DEFAULT 'READ_QUERY',
    is_sensitive boolean NOT NULL DEFAULT false,
    confirmed boolean NOT NULL DEFAULT false,
    result_summary text NOT NULL DEFAULT '',
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_yteem_ai_action_logs_time ON public.yteem_ai_action_logs (created_at DESC);

-- 4. Strict Row Level Security (Admin-only on control tables; Published KB readable by active users)
ALTER TABLE public.yteem_daily_reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_ai_message_alerts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_boss_reminders ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_knowledge_base ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_knowledge_versions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_ai_followups ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_suspicious_alerts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_ai_telemetry_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.yteem_ai_action_logs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS yteem_daily_reports_admin_read ON public.yteem_daily_reports;
CREATE POLICY yteem_daily_reports_admin_read ON public.yteem_daily_reports
    FOR SELECT USING (public.yteem_admin_has_permission('VIEW_REPORTS_ANALYTICS'));

DROP POLICY IF EXISTS yteem_ai_message_alerts_admin_read ON public.yteem_ai_message_alerts;
CREATE POLICY yteem_ai_message_alerts_admin_read ON public.yteem_ai_message_alerts
    FOR SELECT USING (public.yteem_admin_has_permission('VIEW_ALERTS_SECURITY'));

DROP POLICY IF EXISTS yteem_boss_reminders_admin_read ON public.yteem_boss_reminders;
CREATE POLICY yteem_boss_reminders_admin_read ON public.yteem_boss_reminders
    FOR SELECT USING (public.yteem_admin_has_permission('MANAGE_REMINDERS'));

DROP POLICY IF EXISTS yteem_kb_published_read ON public.yteem_knowledge_base;
CREATE POLICY yteem_kb_published_read ON public.yteem_knowledge_base
    FOR SELECT USING (
        (public.yteem_session_is_active() AND status = 'PUBLISHED')
        OR public.yteem_admin_has_permission('VIEW_AI_CONTROL')
        OR public.yteem_admin_has_permission('MANAGE_KNOWLEDGE')
    );

DROP POLICY IF EXISTS yteem_kb_versions_admin_read ON public.yteem_knowledge_versions;
CREATE POLICY yteem_kb_versions_admin_read ON public.yteem_knowledge_versions
    FOR SELECT USING (
        public.yteem_admin_has_permission('VIEW_AI_CONTROL')
        OR public.yteem_admin_has_permission('MANAGE_KNOWLEDGE')
    );

DROP POLICY IF EXISTS yteem_ai_followups_admin_read ON public.yteem_ai_followups;
CREATE POLICY yteem_ai_followups_admin_read ON public.yteem_ai_followups
    FOR SELECT USING (
        public.yteem_admin_has_permission('VIEW_COMMUNICATION')
        OR public.yteem_admin_has_permission('MANAGE_REMINDERS')
    );

DROP POLICY IF EXISTS yteem_suspicious_admin_read ON public.yteem_suspicious_alerts;
CREATE POLICY yteem_suspicious_admin_read ON public.yteem_suspicious_alerts
    FOR SELECT USING (public.yteem_admin_has_permission('VIEW_ALERTS_SECURITY'));

DROP POLICY IF EXISTS yteem_ai_telemetry_admin_read ON public.yteem_ai_telemetry_logs;
CREATE POLICY yteem_ai_telemetry_admin_read ON public.yteem_ai_telemetry_logs
    FOR SELECT USING (
        public.yteem_admin_has_permission('VIEW_AI_CONTROL')
        OR public.yteem_admin_has_permission('VIEW_REPORTS_ANALYTICS')
    );

DROP POLICY IF EXISTS yteem_ai_action_logs_admin_read ON public.yteem_ai_action_logs;
CREATE POLICY yteem_ai_action_logs_admin_read ON public.yteem_ai_action_logs
    FOR SELECT USING (public.yteem_admin_has_permission('USE_BOSS_AI_COMMANDS'));

-- 5. Update yteem_send_chat_message to honor global_ai_enabled, default_new_user_ai_enabled, and update last_active_at
CREATE OR REPLACE FUNCTION public.yteem_send_chat_message(
    p_target_member_uid text,
    p_text text,
    p_attachment_type text DEFAULT 'NONE',
    p_attachment_name text DEFAULT NULL,
    p_attachment_data text DEFAULT NULL,
    p_reply_to_id text DEFAULT NULL,
    p_reply_to_snippet text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_is_admin boolean;
    v_sender record;
    v_target record;
    v_settings record;
    v_clean_text text;
    v_att_type text;
    v_preview text;
    v_sender_role text;
    v_msg_id uuid;
    v_ai_enabled boolean;
    v_ai_mode text;
    v_nonce bigint;
    v_global_ai boolean;
    v_default_ai boolean;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_uid := public.yteem_session_uid();
    v_is_admin := public.yteem_session_is_admin();

    IF NOT v_is_admin AND p_target_member_uid <> v_uid THEN
        RAISE EXCEPTION 'Not authorized to access this chat.';
    END IF;

    v_clean_text := left(trim(coalesce(p_text, '')), 3000);
    v_att_type := upper(coalesce(nullif(trim(p_attachment_type), ''), 'NONE'));
    IF length(v_clean_text) = 0 AND v_att_type = 'NONE' THEN
        RAISE EXCEPTION 'Message or attachment is required.';
    END IF;

    SELECT uid, member_code, full_name, photo_url INTO v_sender FROM public.yteem_users WHERE uid = v_uid;
    SELECT uid, member_code, full_name, photo_url INTO v_target FROM public.yteem_users WHERE uid = p_target_member_uid;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target member not found.';
    END IF;

    SELECT global_ai_enabled, default_new_user_ai_enabled INTO v_settings FROM public.yteem_settings WHERE id = 'global';
    v_global_ai := coalesce(v_settings.global_ai_enabled, true);
    v_default_ai := coalesce(v_settings.default_new_user_ai_enabled, true);

    UPDATE public.yteem_users SET last_active_at = now() WHERE uid = v_uid;

    v_sender_role := CASE WHEN v_is_admin THEN 'ADMIN' ELSE 'MEMBER' END;
    v_preview := CASE
        WHEN length(v_clean_text) > 0 THEN left(v_clean_text, 120)
        WHEN v_att_type = 'DOCUMENT' THEN 'Document: ' || coalesce(p_attachment_name, 'File')
        WHEN v_att_type = 'SCREENSHOT' THEN 'Sent a screenshot'
        ELSE 'Sent a photo'
    END;

    PERFORM set_config('yteem.bypass_ai_guard', 'true', true);

    INSERT INTO public.yteem_conversations (
        member_uid, member_code, member_name, member_photo_url,
        last_message, last_sender_role, unread_by_admin, unread_by_member,
        ai_enabled, ai_mode, handoff_status, ai_updated_by, ai_updated_at, ai_generation_nonce, updated_at
    ) VALUES (
        v_target.uid, v_target.member_code, v_target.full_name, v_target.photo_url,
        v_preview, v_sender_role,
        CASE WHEN v_is_admin THEN 0 ELSE 1 END,
        CASE WHEN v_is_admin THEN 1 ELSE 0 END,
        CASE WHEN v_is_admin THEN false ELSE v_default_ai END,
        CASE WHEN v_is_admin THEN 'human' WHEN v_default_ai THEN 'automatic' ELSE 'human' END,
        CASE WHEN v_is_admin THEN 'in_progress' ELSE 'none' END,
        CASE WHEN v_is_admin THEN v_uid ELSE NULL END,
        CASE WHEN v_is_admin THEN now() ELSE NULL END,
        1,
        now()
    )
    ON CONFLICT (member_uid) DO UPDATE SET
        member_name = v_target.full_name,
        member_photo_url = coalesce(v_target.photo_url, public.yteem_conversations.member_photo_url),
        last_message = v_preview,
        last_sender_role = v_sender_role,
        unread_by_admin = CASE WHEN v_is_admin THEN 0 ELSE public.yteem_conversations.unread_by_admin + 1 END,
        unread_by_member = CASE WHEN v_is_admin THEN public.yteem_conversations.unread_by_member + 1 ELSE 0 END,
        ai_enabled = CASE WHEN v_is_admin THEN false ELSE public.yteem_conversations.ai_enabled END,
        ai_mode = CASE WHEN v_is_admin THEN 'human' ELSE public.yteem_conversations.ai_mode END,
        handoff_status = CASE WHEN v_is_admin THEN 'in_progress' ELSE public.yteem_conversations.handoff_status END,
        ai_updated_by = CASE WHEN v_is_admin THEN v_uid ELSE public.yteem_conversations.ai_updated_by END,
        ai_updated_at = CASE WHEN v_is_admin THEN now() ELSE public.yteem_conversations.ai_updated_at END,
        ai_generation_nonce = public.yteem_conversations.ai_generation_nonce + 1,
        updated_at = now()
    RETURNING ai_enabled, ai_mode, ai_generation_nonce INTO v_ai_enabled, v_ai_mode, v_nonce;

    INSERT INTO public.yteem_messages (
        member_uid, sender_uid, sender_name, sender_role, text,
        attachment_type, attachment_name, attachment_data, reply_to_id, reply_to_snippet, seen, pinned
    ) VALUES (
        v_target.uid, v_uid, coalesce(nullif(v_sender.full_name, ''), 'Member'), v_sender_role, v_clean_text,
        v_att_type, left(p_attachment_name, 200), p_attachment_data, p_reply_to_id, left(p_reply_to_snippet, 140), false, false
    ) RETURNING id INTO v_msg_id;

    IF v_is_admin AND v_target.uid <> v_uid THEN
        INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id, read)
        VALUES (v_target.uid, 'ADMIN_MESSAGE', 'New Message from Boss', v_preview, v_msg_id::text, false);

        INSERT INTO public.yteem_comm_history (member_uid, member_code, member_name, event_type, actor_role, summary)
        VALUES (v_target.uid, v_target.member_code, v_target.full_name, 'ADMIN_REPLY', 'ADMIN', left(v_preview, 180));
    END IF;

    RETURN jsonb_build_object(
        'message_id', v_msg_id,
        'ai_allowed', (NOT v_is_admin AND v_global_ai = true AND v_ai_enabled = true AND v_ai_mode = 'automatic'),
        'ai_generation_nonce', v_nonce
    );
END;
$$;

-- 6. User Preferred Language RPC (Feature 10)
CREATE OR REPLACE FUNCTION public.yteem_set_preferred_language(p_language text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_lang text;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_uid := public.yteem_session_uid();
    v_lang := lower(trim(coalesce(p_language, 'auto')));
    IF v_lang NOT IN ('auto', 'hi', 'hinglish', 'en', 'bho') THEN
        v_lang := 'auto';
    END IF;

    UPDATE public.yteem_users
    SET preferred_language = v_lang,
        last_active_at = now(),
        updated_at = now()
    WHERE uid = v_uid;
END;
$$;

-- 7. Record AI Analysis, Mood Signal, Priority Alert & Telemetry (Features 2, 3, Monitoring)
CREATE OR REPLACE FUNCTION public.yteem_record_ai_analysis(
    p_member_uid text,
    p_source_message_id text,
    p_message_preview text,
    p_category text,
    p_priority text,
    p_mood_signal text,
    p_ai_summary text,
    p_needs_human boolean,
    p_feature_type text DEFAULT 'USER_CHAT',
    p_model_used text DEFAULT '',
    p_success boolean DEFAULT true,
    p_latency_ms bigint DEFAULT 0,
    p_detected_language text DEFAULT NULL,
    p_error_message text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_user record;
    v_settings record;
    v_cat text;
    v_prio text;
    v_trigger boolean;
BEGIN
    IF NOT public.yteem_session_is_active() THEN
        RAISE EXCEPTION 'Active session required.';
    END IF;
    v_uid := public.yteem_session_uid();
    IF p_member_uid <> v_uid AND NOT public.yteem_session_is_admin() THEN
        RAISE EXCEPTION 'Not authorized.';
    END IF;

    SELECT uid, member_code, full_name INTO v_user FROM public.yteem_users WHERE uid = p_member_uid;
    IF NOT FOUND THEN RETURN; END IF;

    v_cat := upper(trim(coalesce(p_category, 'NORMAL')));
    IF v_cat NOT IN ('NORMAL','IMPORTANT','URGENT','PAYMENT_ISSUE','ACCOUNT_ISSUE','BOSS_COMMUNICATION','TECHNICAL_ISSUE','BUSINESS_PROPOSAL','COMPLAINT') THEN
        v_cat := 'NORMAL';
    END IF;

    v_prio := upper(trim(coalesce(p_priority, 'LOW')));
    IF v_prio NOT IN ('LOW','MEDIUM','HIGH','URGENT') THEN
        v_prio := 'LOW';
    END IF;

    PERFORM set_config('yteem.bypass_ai_guard', 'true', true);

    UPDATE public.yteem_conversations
    SET mood_signal = nullif(left(trim(coalesce(p_mood_signal, '')), 40), ''),
        conversation_category = v_cat,
        priority_level = v_prio,
        ai_short_summary = nullif(left(trim(coalesce(p_ai_summary, '')), 260), ''),
        last_ai_error = CASE WHEN p_success THEN NULL ELSE left(coalesce(p_error_message, 'AI error'), 300) END,
        handoff_status = CASE
            WHEN p_needs_human AND handoff_status = 'none' THEN 'requested'
            ELSE handoff_status
        END,
        updated_at = now()
    WHERE member_uid = p_member_uid;

    INSERT INTO public.yteem_ai_telemetry_logs (
        member_uid, member_code, feature_type, model_used, success, escalated, latency_ms, detected_language, error_message
    ) VALUES (
        p_member_uid, v_user.member_code, left(coalesce(p_feature_type, 'USER_CHAT'), 40),
        left(coalesce(p_model_used, ''), 80), coalesce(p_success, true), coalesce(p_needs_human, false),
        greatest(0, coalesce(p_latency_ms, 0)), left(p_detected_language, 24), left(p_error_message, 300)
    );

    -- Create deduped Important Message Alert ONLY when category is non-NORMAL and enabled in Admin settings
    IF v_cat <> 'NORMAL' AND length(trim(coalesce(p_source_message_id, ''))) > 0 THEN
        SELECT alert_enabled_categories INTO v_settings FROM public.yteem_settings WHERE id = 'global';
        v_trigger := coalesce(v_settings.alert_enabled_categories, '["IMPORTANT","URGENT","PAYMENT_ISSUE","ACCOUNT_ISSUE","BOSS_COMMUNICATION","BUSINESS_PROPOSAL","COMPLAINT"]'::jsonb) ? v_cat;
        IF v_trigger OR v_prio IN ('HIGH', 'URGENT') THEN
            INSERT INTO public.yteem_ai_message_alerts (
                source_message_id, member_uid, member_code, member_name,
                message_preview, category, priority, mood_signal, ai_summary
            ) VALUES (
                left(trim(p_source_message_id), 120),
                v_user.uid, v_user.member_code, v_user.full_name,
                left(trim(coalesce(p_message_preview, '')), 260),
                v_cat, v_prio, left(p_mood_signal, 40), left(p_ai_summary, 260)
            )
            ON CONFLICT (source_message_id) DO NOTHING;

            IF v_cat IN ('URGENT', 'PAYMENT_ISSUE', 'BOSS_COMMUNICATION', 'COMPLAINT') THEN
                PERFORM public.yteem_notify_admins_deduped(
                    'IMPORTANT_MESSAGE',
                    'Priority Alert · ' || replace(v_cat, '_', ' '),
                    v_user.full_name || ' (' || v_user.member_code || '): ' || left(trim(coalesce(p_message_preview, '')), 180),
                    left(trim(p_source_message_id), 120)
                );
            END IF;
        END IF;
    END IF;
END;
$$;

-- 8. Mark Important Message Alert Reviewed
CREATE OR REPLACE FUNCTION public.yteem_admin_review_message_alert(
    p_alert_id uuid,
    p_reviewed boolean DEFAULT true
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
BEGIN
    IF NOT public.yteem_admin_has_permission('MANAGE_ALERTS_SECURITY') THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    UPDATE public.yteem_ai_message_alerts
    SET reviewed = coalesce(p_reviewed, true),
        reviewed_by_uid = public.yteem_session_uid(),
        reviewed_at = CASE WHEN coalesce(p_reviewed, true) THEN now() ELSE NULL END
    WHERE id = p_alert_id;
END;
$$;

-- 9. Boss Personal Reminders RPCs (Feature 5)
CREATE OR REPLACE FUNCTION public.yteem_admin_upsert_reminder(
    p_id uuid DEFAULT NULL,
    p_title text DEFAULT '',
    p_description text DEFAULT '',
    p_remind_at timestamptz DEFAULT now() + interval '1 hour',
    p_recurrence text DEFAULT 'NONE',
    p_source_prompt text DEFAULT NULL,
    p_linked_member_uid text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_title text;
    v_rec text;
    v_id uuid;
BEGIN
    IF NOT public.yteem_admin_has_permission('MANAGE_REMINDERS') THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    v_uid := public.yteem_session_uid();
    v_title := left(trim(coalesce(p_title, '')), 200);
    IF length(v_title) < 2 THEN
        RAISE EXCEPTION 'Reminder title is required.';
    END IF;
    v_rec := upper(trim(coalesce(p_recurrence, 'NONE')));
    IF v_rec NOT IN ('NONE', 'DAILY', 'WEEKLY', 'MONTHLY') THEN v_rec := 'NONE'; END IF;

    IF p_id IS NULL THEN
        INSERT INTO public.yteem_boss_reminders (
            created_by_uid, title, description, remind_at, timezone, recurrence, status, source_prompt, linked_member_uid
        ) VALUES (
            v_uid, v_title, left(trim(coalesce(p_description, '')), 1000),
            coalesce(p_remind_at, now() + interval '1 hour'), 'Asia/Kolkata', v_rec, 'PENDING',
            left(p_source_prompt, 400), nullif(trim(coalesce(p_linked_member_uid, '')), '')
        ) RETURNING id INTO v_id;
    ELSE
        UPDATE public.yteem_boss_reminders
        SET title = v_title,
            description = left(trim(coalesce(p_description, '')), 1000),
            remind_at = coalesce(p_remind_at, remind_at),
            recurrence = v_rec,
            linked_member_uid = nullif(trim(coalesce(p_linked_member_uid, '')), ''),
            updated_at = now()
        WHERE id = p_id
        RETURNING id INTO v_id;
    END IF;
    RETURN v_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_update_reminder_status(
    p_id uuid,
    p_status text,
    p_snooze_until timestamptz DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_st text;
    v_rem record;
    v_next timestamptz;
BEGIN
    IF NOT public.yteem_admin_has_permission('MANAGE_REMINDERS') THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    v_st := upper(trim(coalesce(p_status, 'COMPLETED')));
    IF v_st NOT IN ('PENDING', 'COMPLETED', 'SNOOZED', 'CANCELLED') THEN
        RAISE EXCEPTION 'Invalid reminder status.';
    END IF;

    SELECT * INTO v_rem FROM public.yteem_boss_reminders WHERE id = p_id;
    IF NOT FOUND THEN RETURN; END IF;

    UPDATE public.yteem_boss_reminders
    SET status = v_st,
        remind_at = CASE WHEN v_st = 'SNOOZED' AND p_snooze_until IS NOT NULL THEN p_snooze_until ELSE remind_at END,
        completed_at = CASE WHEN v_st = 'COMPLETED' THEN now() ELSE NULL END,
        updated_at = now()
    WHERE id = p_id;

    -- Auto-schedule next occurrence for recurring reminders when marked COMPLETED
    IF v_st = 'COMPLETED' AND v_rem.recurrence IN ('DAILY', 'WEEKLY', 'MONTHLY') THEN
        v_next := CASE v_rem.recurrence
            WHEN 'DAILY' THEN v_rem.remind_at + interval '1 day'
            WHEN 'WEEKLY' THEN v_rem.remind_at + interval '7 days'
            ELSE v_rem.remind_at + interval '1 month'
        END;
        INSERT INTO public.yteem_boss_reminders (
            created_by_uid, title, description, remind_at, timezone, recurrence, status, source_prompt, linked_member_uid
        ) VALUES (
            v_rem.created_by_uid, v_rem.title, v_rem.description, v_next, v_rem.timezone,
            v_rem.recurrence, 'PENDING', v_rem.source_prompt, v_rem.linked_member_uid
        );
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_delete_reminder(p_id uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
BEGIN
    IF NOT public.yteem_admin_has_permission('MANAGE_REMINDERS') THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    DELETE FROM public.yteem_boss_reminders WHERE id = p_id;
END;
$$;

-- 10. Smart Knowledge Base RPCs with Version History (Feature 6)
CREATE OR REPLACE FUNCTION public.yteem_admin_save_knowledge(
    p_id uuid DEFAULT NULL,
    p_title text DEFAULT '',
    p_category text DEFAULT 'General',
    p_content text DEFAULT '',
    p_status text DEFAULT 'DRAFT',
    p_has_conflict boolean DEFAULT false,
    p_conflict_note text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_name text;
    v_title text;
    v_cat text;
    v_content text;
    v_status text;
    v_ver integer;
    v_id uuid;
BEGIN
    IF NOT public.yteem_admin_has_permission('MANAGE_KNOWLEDGE') THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    v_uid := public.yteem_session_uid();
    SELECT full_name INTO v_name FROM public.yteem_users WHERE uid = v_uid;

    v_title := left(trim(coalesce(p_title, '')), 200);
    v_cat := left(trim(coalesce(nullif(p_category, ''), 'General')), 80);
    v_content := left(trim(coalesce(p_content, '')), 6000);
    v_status := upper(trim(coalesce(p_status, 'DRAFT')));
    IF length(v_title) < 2 OR length(v_content) < 4 THEN
        RAISE EXCEPTION 'Title and content are required.';
    END IF;
    IF v_status NOT IN ('DRAFT', 'PUBLISHED', 'ARCHIVED') THEN v_status := 'DRAFT'; END IF;

    IF p_id IS NULL THEN
        v_ver := 1;
        INSERT INTO public.yteem_knowledge_base (
            title, category, content, status, version_number, has_conflict, conflict_note, updated_by_uid, updated_by_name
        ) VALUES (
            v_title, v_cat, v_content, v_status, v_ver, coalesce(p_has_conflict, false), left(p_conflict_note, 400), v_uid, coalesce(v_name, 'Admin')
        ) RETURNING id INTO v_id;
    ELSE
        SELECT coalesce(version_number, 1) + 1 INTO v_ver FROM public.yteem_knowledge_base WHERE id = p_id;
        IF v_ver IS NULL THEN RAISE EXCEPTION 'Knowledge entry not found.'; END IF;
        UPDATE public.yteem_knowledge_base
        SET title = v_title,
            category = v_cat,
            content = v_content,
            status = v_status,
            version_number = v_ver,
            has_conflict = coalesce(p_has_conflict, false),
            conflict_note = left(p_conflict_note, 400),
            updated_by_uid = v_uid,
            updated_by_name = coalesce(v_name, 'Admin'),
            updated_at = now()
        WHERE id = p_id
        RETURNING id INTO v_id;
    END IF;

    INSERT INTO public.yteem_knowledge_versions (
        article_id, version_number, title, category, content, status, edited_by_uid, edited_by_name
    ) VALUES (
        v_id, v_ver, v_title, v_cat, v_content, v_status, v_uid, coalesce(v_name, 'Admin')
    );

    RETURN v_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_set_knowledge_status(
    p_id uuid,
    p_status text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_status text;
    v_uid text;
    v_name text;
BEGIN
    IF NOT public.yteem_admin_has_permission('MANAGE_KNOWLEDGE') THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    v_status := upper(trim(coalesce(p_status, 'DRAFT')));
    IF v_status NOT IN ('DRAFT', 'PUBLISHED', 'ARCHIVED') THEN
        RAISE EXCEPTION 'Invalid knowledge status.';
    END IF;
    v_uid := public.yteem_session_uid();
    SELECT full_name INTO v_name FROM public.yteem_users WHERE uid = v_uid;

    UPDATE public.yteem_knowledge_base
    SET status = v_status,
        updated_by_uid = v_uid,
        updated_by_name = coalesce(v_name, 'Admin'),
        updated_at = now()
    WHERE id = p_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_delete_knowledge(p_id uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
BEGIN
    IF NOT public.yteem_admin_has_permission('MANAGE_KNOWLEDGE') THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    DELETE FROM public.yteem_knowledge_base WHERE id = p_id;
END;
$$;

-- 11. Automatic Follow-Ups RPCs (Feature 8)
CREATE OR REPLACE FUNCTION public.yteem_admin_upsert_followup(
    p_dedupe_key text,
    p_followup_type text,
    p_member_uid text,
    p_ref_id text,
    p_message text,
    p_scheduled_for timestamptz
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_user record;
BEGIN
    IF NOT (public.yteem_admin_has_permission('MANAGE_COMMUNICATION') OR public.yteem_admin_has_permission('MANAGE_REMINDERS')) THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    SELECT uid, member_code, full_name INTO v_user FROM public.yteem_users WHERE uid = p_member_uid;
    IF NOT FOUND THEN RETURN; END IF;

    INSERT INTO public.yteem_ai_followups (
        dedupe_key, followup_type, member_uid, member_code, member_name, ref_id, message, scheduled_for, status
    ) VALUES (
        left(trim(p_dedupe_key), 140), upper(left(trim(coalesce(p_followup_type, 'SUPPORT')), 32)),
        v_user.uid, v_user.member_code, v_user.full_name, left(p_ref_id, 100),
        left(trim(p_message), 600), coalesce(p_scheduled_for, now()), 'SCHEDULED'
    )
    ON CONFLICT (dedupe_key) DO NOTHING;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_update_followup_status(
    p_id uuid,
    p_status text,
    p_send_now boolean DEFAULT false
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_st text;
    v_fu record;
    v_user record;
BEGIN
    IF NOT (public.yteem_admin_has_permission('MANAGE_COMMUNICATION') OR public.yteem_admin_has_permission('MANAGE_REMINDERS')) THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    v_st := upper(trim(coalesce(p_status, 'SCHEDULED')));
    IF v_st NOT IN ('SCHEDULED', 'SENT', 'PAUSED', 'RESOLVED', 'CANCELLED') THEN
        RAISE EXCEPTION 'Invalid follow-up status.';
    END IF;

    SELECT * INTO v_fu FROM public.yteem_ai_followups WHERE id = p_id;
    IF NOT FOUND THEN RETURN; END IF;

    IF p_send_now AND v_fu.status IN ('SCHEDULED', 'PAUSED') THEN
        SELECT notify_work, notify_wallet, notify_posts INTO v_user FROM public.yteem_users WHERE uid = v_fu.member_uid;
        -- Respect user notification preferences
        IF (v_fu.followup_type = 'WITHDRAWAL' AND coalesce(v_user.notify_wallet, true))
           OR (v_fu.followup_type = 'TASK' AND coalesce(v_user.notify_work, true))
           OR (v_fu.followup_type NOT IN ('WITHDRAWAL', 'TASK')) THEN
            INSERT INTO public.yteem_notifications (member_uid, type, title, body, ref_id, read)
            VALUES (v_fu.member_uid, 'FOLLOW_UP', 'Yteem Follow-Up · ' || v_fu.followup_type, v_fu.message, v_fu.ref_id, false);
        END IF;
        v_st := 'SENT';
    END IF;

    UPDATE public.yteem_ai_followups
    SET status = v_st,
        sent_at = CASE WHEN v_st = 'SENT' THEN now() ELSE sent_at END,
        updated_at = now()
    WHERE id = p_id;
END;
$$;

-- 12. Suspicious Activity Alerts RPCs (Feature 9 — Advisory Only, NEVER auto-bans/freezes)
CREATE OR REPLACE FUNCTION public.yteem_admin_upsert_suspicious_alert(
    p_dedupe_key text,
    p_member_uid text,
    p_signal_type text,
    p_severity text,
    p_summary text,
    p_evidence_json text DEFAULT '{}'
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_user record;
BEGIN
    IF NOT public.yteem_admin_has_permission('MANAGE_ALERTS_SECURITY') THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    SELECT uid, member_code, full_name INTO v_user FROM public.yteem_users WHERE uid = p_member_uid;
    IF NOT FOUND THEN RETURN; END IF;

    INSERT INTO public.yteem_suspicious_alerts (
        dedupe_key, member_uid, member_code, member_name, signal_type, severity, summary, evidence_json, status
    ) VALUES (
        left(trim(p_dedupe_key), 140), v_user.uid, v_user.member_code, v_user.full_name,
        upper(left(trim(coalesce(p_signal_type, 'DUPLICATE_LINK')), 40)),
        upper(left(trim(coalesce(p_severity, 'MEDIUM')), 16)),
        left(trim(p_summary), 500), left(coalesce(p_evidence_json, '{}'), 2000), 'OPEN'
    )
    ON CONFLICT (dedupe_key) DO NOTHING;
END;
$$;

CREATE OR REPLACE FUNCTION public.yteem_admin_review_suspicious_alert(
    p_id uuid,
    p_status text,
    p_admin_notes text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_st text;
    v_uid text;
    v_name text;
BEGIN
    IF NOT public.yteem_admin_has_permission('MANAGE_ALERTS_SECURITY') THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    v_st := upper(trim(coalesce(p_status, 'UNDER_REVIEW')));
    IF v_st NOT IN ('OPEN', 'UNDER_REVIEW', 'LEGITIMATE', 'ESCALATED', 'CLOSED') THEN
        RAISE EXCEPTION 'Invalid review status.';
    END IF;
    v_uid := public.yteem_session_uid();
    SELECT full_name INTO v_name FROM public.yteem_users WHERE uid = v_uid;

    UPDATE public.yteem_suspicious_alerts
    SET status = v_st,
        admin_notes = CASE WHEN p_admin_notes IS NOT NULL THEN left(trim(p_admin_notes), 1500) ELSE admin_notes END,
        reviewed_by_uid = v_uid,
        reviewed_at = now(),
        updated_at = now()
    WHERE id = p_id;

    INSERT INTO public.yteem_audit_logs (actor_uid, actor_name, action, target_type, target_id, details)
    VALUES (v_uid, coalesce(v_name, 'Admin'), 'SUSPICIOUS_ALERT_' || v_st, 'SUSPICIOUS_ALERT', p_id::text, left(coalesce(p_admin_notes, 'Status updated to ' || v_st), 300));
END;
$$;

-- 13. Save Daily Report Snapshot RPC (Feature 1)
CREATE OR REPLACE FUNCTION public.yteem_admin_save_daily_report(
    p_report_date text,
    p_period_label text,
    p_metrics_json text,
    p_executive_summary text
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_id uuid;
BEGIN
    IF NOT public.yteem_admin_has_permission('VIEW_REPORTS_ANALYTICS') THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    INSERT INTO public.yteem_daily_reports (report_date, period_label, metrics_json, executive_summary, generated_by_uid)
    VALUES (
        left(trim(coalesce(p_report_date, to_char(now() AT TIME ZONE 'Asia/Kolkata', 'YYYY-MM-DD'))), 32),
        left(trim(coalesce(p_period_label, 'Today')), 64),
        left(coalesce(p_metrics_json, '{}'), 12000),
        left(coalesce(p_executive_summary, ''), 4000),
        public.yteem_session_uid()
    ) RETURNING id INTO v_id;
    RETURN v_id;
END;
$$;

-- 14. Log Boss AI Command / Action Execution (Features 11 & 12)
CREATE OR REPLACE FUNCTION public.yteem_admin_log_ai_action(
    p_command_text text,
    p_action_type text,
    p_is_sensitive boolean,
    p_confirmed boolean,
    p_result_summary text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_name text;
BEGIN
    IF NOT public.yteem_admin_has_permission('USE_BOSS_AI_COMMANDS') THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    v_uid := public.yteem_session_uid();
    SELECT full_name INTO v_name FROM public.yteem_users WHERE uid = v_uid;

    INSERT INTO public.yteem_ai_action_logs (
        admin_uid, admin_name, command_text, action_type, is_sensitive, confirmed, result_summary
    ) VALUES (
        v_uid, coalesce(v_name, 'Admin'), left(trim(coalesce(p_command_text, '')), 500),
        upper(left(trim(coalesce(p_action_type, 'READ_QUERY')), 60)),
        coalesce(p_is_sensitive, false), coalesce(p_confirmed, false),
        left(trim(coalesce(p_result_summary, '')), 800)
    );

    IF coalesce(p_is_sensitive, false) AND coalesce(p_confirmed, false) THEN
        INSERT INTO public.yteem_audit_logs (actor_uid, actor_name, action, target_type, target_id, details)
        VALUES (v_uid, coalesce(v_name, 'Admin'), 'BOSS_AI_' || upper(left(coalesce(p_action_type, 'ACTION'), 40)), 'AI_ACTION', v_uid, left(coalesce(p_result_summary, ''), 300));
    END IF;
END;
$$;

-- 15. Super Admin Role Management RPC (RBAC)
CREATE OR REPLACE FUNCTION public.yteem_super_admin_set_role(
    p_target_uid text,
    p_admin_role text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_actor_name text;
    v_target_name text;
    v_role text;
    v_base_role text;
BEGIN
    IF public.yteem_session_admin_role() <> 'SUPER_ADMIN' THEN
        RAISE EXCEPTION 'Only Super Admin can change admin roles.';
    END IF;
    v_uid := public.yteem_session_uid();
    IF p_target_uid = v_uid THEN
        RAISE EXCEPTION 'You cannot demote your own Super Admin account.';
    END IF;

    v_role := upper(trim(coalesce(p_admin_role, 'MEMBER')));
    IF v_role NOT IN ('MEMBER', 'SUPER_ADMIN', 'SUPPORT_ADMIN', 'TASK_ADMIN', 'PAYMENT_ADMIN', 'ANALYTICS_ADMIN') THEN
        RAISE EXCEPTION 'Invalid admin role.';
    END IF;

    v_base_role := CASE WHEN v_role = 'MEMBER' THEN 'MEMBER' ELSE 'ADMIN' END;

    SELECT full_name INTO v_actor_name FROM public.yteem_users WHERE uid = v_uid;
    SELECT full_name INTO v_target_name FROM public.yteem_users WHERE uid = p_target_uid;
    IF NOT FOUND THEN RAISE EXCEPTION 'User not found.'; END IF;

    UPDATE public.yteem_users
    SET role = v_base_role,
        admin_role = v_role,
        updated_at = now()
    WHERE uid = p_target_uid;

    INSERT INTO public.yteem_audit_logs (actor_uid, actor_name, action, target_type, target_id, details)
    VALUES (v_uid, coalesce(v_actor_name, 'Super Admin'), 'ADMIN_ROLE_CHANGED', 'USER', p_target_uid, coalesce(v_target_name, p_target_uid) || ' assigned role ' || v_role);
END;
$$;

-- 16. Update Admin Control Center Settings RPC
CREATE OR REPLACE FUNCTION public.yteem_admin_update_control_settings(
    p_global_ai_enabled boolean,
    p_default_new_user_ai_enabled boolean,
    p_smart_reply_enabled boolean,
    p_daily_report_time_ist text,
    p_alert_enabled_categories jsonb,
    p_followup_delay_hours integer,
    p_referral_commission_amount bigint
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_uid text;
    v_name text;
    v_time time;
BEGIN
    IF NOT (public.yteem_admin_has_permission('MANAGE_AI_CONTROL') OR public.yteem_admin_has_permission('MANAGE_SETTINGS')) THEN
        RAISE EXCEPTION 'Permission denied.';
    END IF;
    v_uid := public.yteem_session_uid();
    SELECT full_name INTO v_name FROM public.yteem_users WHERE uid = v_uid;
    v_time := coalesce(nullif(trim(p_daily_report_time_ist), ''), '21:00')::time;

    UPDATE public.yteem_settings
    SET global_ai_enabled = coalesce(p_global_ai_enabled, true),
        default_new_user_ai_enabled = coalesce(p_default_new_user_ai_enabled, true),
        smart_reply_enabled = coalesce(p_smart_reply_enabled, true),
        daily_report_time_ist = to_char(v_time, 'HH24:MI'),
        alert_enabled_categories = coalesce(p_alert_enabled_categories, alert_enabled_categories),
        followup_delay_hours = greatest(1, least(168, coalesce(p_followup_delay_hours, 24))),
        referral_commission_amount = greatest(0, coalesce(p_referral_commission_amount, 50)),
        updated_at = now()
    WHERE id = 'global';

    INSERT INTO public.yteem_audit_logs (actor_uid, actor_name, action, target_type, target_id, details)
    VALUES (
        v_uid, coalesce(v_name, 'Admin'), 'CONTROL_SETTINGS_UPDATED', 'SETTINGS', 'global',
        'Global AI=' || coalesce(p_global_ai_enabled, true)::text || ', Report=' || to_char(v_time, 'HH24:MI') || ' IST, FollowUp=' || coalesce(p_followup_delay_hours, 24)::text || 'h'
    );
END;
$$;

GRANT EXECUTE ON FUNCTION public.yteem_session_admin_role() TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_has_permission(text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_set_preferred_language(text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_record_ai_analysis(text, text, text, text, text, text, text, boolean, text, text, boolean, bigint, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_review_message_alert(uuid, boolean) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_upsert_reminder(uuid, text, text, timestamptz, text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_update_reminder_status(uuid, text, timestamptz) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_delete_reminder(uuid) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_save_knowledge(uuid, text, text, text, text, boolean, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_set_knowledge_status(uuid, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_delete_knowledge(uuid) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_upsert_followup(text, text, text, text, text, timestamptz) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_update_followup_status(uuid, text, boolean) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_upsert_suspicious_alert(text, text, text, text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_review_suspicious_alert(uuid, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_save_daily_report(text, text, text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_log_ai_action(text, text, boolean, boolean, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_super_admin_set_role(text, text) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.yteem_admin_update_control_settings(boolean, boolean, boolean, text, jsonb, integer, bigint) TO anon, authenticated;

-- ============================================================================
-- 10. LIVE IN-APP UPDATE POPUP & ADMIN RELEASE MANAGER (ADDITIVE)
-- ============================================================================

ALTER TABLE public.yteem_settings
    ADD COLUMN IF NOT EXISTS update_enabled boolean NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS latest_version_code integer NOT NULL DEFAULT 2,
    ADD COLUMN IF NOT EXISTS latest_version_name text NOT NULL DEFAULT '2.0',
    ADD COLUMN IF NOT EXISTS update_title text NOT NULL DEFAULT 'Naya Update Taiyar Hai!',
    ADD COLUMN IF NOT EXISTS update_notes text NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS update_download_url text NOT NULL DEFAULT '';

-- ============================================================================
-- 11. HYBRID LIVE IN-APP CONTENT & FEATURE BUNDLE UPDATES (ADDITIVE)
-- ============================================================================

ALTER TABLE public.yteem_settings
    ADD COLUMN IF NOT EXISTS live_bundle_version integer NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS live_update_enabled boolean NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS live_update_title text NOT NULL DEFAULT 'Live In-App Update Taiyar Hai!',
    ADD COLUMN IF NOT EXISTS live_update_notes text NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS live_feature_flags_json text NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS live_home_cards_json text NOT NULL DEFAULT '';

-- ============================================================================
-- 12. ADMIN-CONFIGURABLE PERMANENT GEMINI AI API KEY (ADDITIVE)
-- ============================================================================

ALTER TABLE public.yteem_settings
    ADD COLUMN IF NOT EXISTS gemini_api_key text NOT NULL DEFAULT '';

