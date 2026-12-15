-- =====================================================================
-- The Poorks App - Schema Supabase / PostgreSQL (v3)
--
-- Database nuovo, senza collegamenti legacy a device_id. L'identita stabile
-- e' user_accounts.user_id; la sessione anonima Supabase e' solo trasporto.
-- =====================================================================

-- La v3 sostituisce completamente lo schema v2. I dati di sviluppo possono
-- essere ricreati: DROP CASCADE elimina anche policy, trigger e dipendenze
-- legacy prima della ricostruzione idempotente.
DROP VIEW IF EXISTS public.group_member_profiles;
DROP VIEW IF EXISTS public.group_leaderboard_view;
DROP FUNCTION IF EXISTS public.register_account(TEXT, TEXT, TEXT, TEXT) CASCADE;
DROP FUNCTION IF EXISTS public.join_group_by_invite_code(TEXT, TEXT, TEXT, BOOLEAN, TEXT) CASCADE;
DROP FUNCTION IF EXISTS public.account_profile_json(TEXT) CASCADE;
DROP FUNCTION IF EXISTS public.sync_account_profile(TEXT) CASCADE;
DROP FUNCTION IF EXISTS public.current_device_id() CASCADE;
DROP FUNCTION IF EXISTS public.is_group_admin(UUID) CASCADE;
DROP FUNCTION IF EXISTS public.assert_password_attempt_allowed(UUID, TEXT) CASCADE;
DROP FUNCTION IF EXISTS public.record_password_attempt(UUID, TEXT, BOOLEAN) CASCADE;
DROP TABLE IF EXISTS public.ratings CASCADE;
DROP TABLE IF EXISTS public.subject_instances CASCADE;
DROP TABLE IF EXISTS public.group_members CASCADE;
DROP TABLE IF EXISTS public.groups CASCADE;
DROP TABLE IF EXISTS public.account_login_attempts CASCADE;
DROP TABLE IF EXISTS public.account_auth_links CASCADE;
DROP TABLE IF EXISTS public.device_auth_links CASCADE;
DROP TABLE IF EXISTS public.device_recovery_codes CASCADE;
DROP TABLE IF EXISTS public.user_accounts CASCADE;

CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA extensions;

CREATE TABLE public.user_accounts (
    user_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nickname VARCHAR(30) NOT NULL,
    password_hash TEXT NOT NULL,
    avatar_data TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT user_accounts_nickname_chk CHECK (nickname ~ '^[A-Za-z0-9._-]{3,30}$')
);

CREATE UNIQUE INDEX idx_user_accounts_nickname_ci ON public.user_accounts (lower(nickname));

CREATE TABLE public.account_auth_links (
    auth_user_id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES public.user_accounts(user_id) ON DELETE CASCADE,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_account_auth_links_user_id ON public.account_auth_links(user_id);

CREATE TABLE public.account_login_attempts (
    auth_user_id UUID NOT NULL,
    user_id UUID NOT NULL REFERENCES public.user_accounts(user_id) ON DELETE CASCADE,
    failed_count INTEGER NOT NULL DEFAULT 0,
    last_failed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (auth_user_id, user_id)
);

CREATE TABLE public.groups (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invite_code VARCHAR(12) UNIQUE NOT NULL,
    name VARCHAR(80) NOT NULL,
    owner_user_id UUID NOT NULL REFERENCES public.user_accounts(user_id),
    subject_type VARCHAR(20) NOT NULL CHECK (subject_type IN ('REAL', 'FICTIONAL')),
    allow_anonymous_ratings BOOLEAN NOT NULL DEFAULT true,
    count_anonymous_in_results BOOLEAN NOT NULL DEFAULT true,
    categories JSONB NOT NULL,
    bonuses JSONB NOT NULL,
    score_max NUMERIC(4,1) NOT NULL,
    score_step NUMERIC(2,1) NOT NULL,
    logo_uri TEXT,
    comments_enabled BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT groups_scoring_chk CHECK (
        score_max BETWEEN 1 AND 100
        AND score_step IN (0.5, 1.0)
        AND jsonb_typeof(categories) = 'array'
        AND jsonb_array_length(categories) BETWEEN 1 AND 5
        AND jsonb_typeof(bonuses) = 'array'
        AND jsonb_array_length(bonuses) <= 3
    )
);

CREATE TABLE public.group_members (
    group_id UUID NOT NULL REFERENCES public.groups(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.user_accounts(user_id) ON DELETE CASCADE,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (group_id, user_id)
);

CREATE TABLE public.subject_instances (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL REFERENCES public.groups(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    subtitle VARCHAR(80),
    subject_type VARCHAR(20) NOT NULL CHECK (subject_type IN ('REAL', 'FICTIONAL')),
    avatar_data TEXT,
    source_url TEXT,
    created_by_user_id UUID NOT NULL REFERENCES public.user_accounts(user_id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT subject_source_url_chk CHECK (
        source_url IS NULL OR source_url ~ '^https?://[^[:space:]]+$'
    )
);

CREATE TABLE public.ratings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subject_instance_id UUID NOT NULL REFERENCES public.subject_instances(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.user_accounts(user_id) ON DELETE CASCADE,
    author_nickname VARCHAR(50),
    is_anonymous BOOLEAN NOT NULL DEFAULT false,
    scores JSONB NOT NULL,
    awarded_bonuses JSONB NOT NULL,
    note VARCHAR(280),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT unique_vote_per_user UNIQUE (subject_instance_id, user_id),
    CONSTRAINT ratings_payload_chk CHECK (
        jsonb_typeof(scores) = 'array' AND jsonb_typeof(awarded_bonuses) = 'array'
    )
);

CREATE INDEX idx_subject_instances_group_id ON public.subject_instances(group_id);
CREATE INDEX idx_ratings_subject_instance_id ON public.ratings(subject_instance_id);
CREATE INDEX idx_ratings_user_id ON public.ratings(user_id);
CREATE INDEX idx_group_members_user_id ON public.group_members(user_id);

-- =====================================================================
-- Identita e validazione account
-- =====================================================================

CREATE OR REPLACE FUNCTION public.current_user_id()
RETURNS UUID
LANGUAGE sql STABLE SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
    SELECT links.user_id
    FROM public.account_auth_links AS links
    JOIN public.user_accounts AS accounts ON accounts.user_id = links.user_id
    WHERE links.auth_user_id = auth.uid() AND links.is_active
$$;

CREATE OR REPLACE FUNCTION public.validated_account_nickname(p_nickname TEXT)
RETURNS TEXT LANGUAGE plpgsql IMMUTABLE
SET search_path = pg_catalog
AS $$
DECLARE v_nickname TEXT := btrim(coalesce(p_nickname, ''));
BEGIN
    IF v_nickname !~ '^[A-Za-z0-9._-]{3,30}$' THEN
        RAISE EXCEPTION 'Nickname non valido: usa da 3 a 30 caratteri tra lettere, numeri, punto, trattino o underscore.'
            USING ERRCODE = '22023';
    END IF;
    RETURN v_nickname;
END;
$$;

CREATE OR REPLACE FUNCTION public.assert_account_password(p_password TEXT)
RETURNS VOID LANGUAGE plpgsql IMMUTABLE
SET search_path = pg_catalog
AS $$
BEGIN
    IF p_password IS NULL OR char_length(p_password) NOT BETWEEN 8 AND 64 OR btrim(p_password) = '' THEN
        RAISE EXCEPTION 'La password deve avere da 8 a 64 caratteri.' USING ERRCODE = '22023';
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.validated_account_avatar(p_avatar_data TEXT)
RETURNS TEXT LANGUAGE plpgsql IMMUTABLE
SET search_path = pg_catalog
AS $$
BEGIN
    IF p_avatar_data IS NULL OR btrim(p_avatar_data) = '' THEN RETURN NULL; END IF;
    IF p_avatar_data NOT LIKE 'data:image/%' OR length(p_avatar_data) > 200000 THEN
        RAISE EXCEPTION 'Avatar non valido: scegli un''immagine più piccola.' USING ERRCODE = '22023';
    END IF;
    RETURN p_avatar_data;
END;
$$;

CREATE OR REPLACE FUNCTION public.account_profile_json(p_user_id UUID)
RETURNS JSONB LANGUAGE sql STABLE
SET search_path = pg_catalog, public
AS $$
    SELECT jsonb_build_object('user_id', user_id, 'nickname', nickname, 'avatar_data', avatar_data)
    FROM public.user_accounts WHERE user_id = p_user_id;
$$;

CREATE OR REPLACE FUNCTION public.sync_account_profile(p_user_id UUID)
RETURNS VOID LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
DECLARE v_nickname TEXT; v_avatar TEXT;
BEGIN
    SELECT nickname, avatar_data INTO v_nickname, v_avatar
    FROM public.user_accounts WHERE user_id = p_user_id;
    IF NOT FOUND THEN RETURN; END IF;

    UPDATE public.ratings
    SET author_nickname = v_nickname
    WHERE user_id = p_user_id AND NOT is_anonymous AND author_nickname IS DISTINCT FROM v_nickname;
END;
$$;

CREATE OR REPLACE FUNCTION public.register_account(
    p_nickname TEXT,
    p_password TEXT,
    p_avatar_data TEXT DEFAULT NULL
)
RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER
SET search_path = pg_catalog, public, extensions
AS $$
DECLARE
    v_auth_uid UUID := auth.uid();
    v_nickname TEXT := public.validated_account_nickname(p_nickname);
    v_avatar TEXT := public.validated_account_avatar(p_avatar_data);
    v_user_id UUID;
BEGIN
    IF v_auth_uid IS NULL THEN RAISE EXCEPTION 'Sessione Supabase non valida.' USING ERRCODE = '42501'; END IF;
    PERFORM public.assert_account_password(p_password);
    IF EXISTS (SELECT 1 FROM public.user_accounts WHERE lower(nickname) = lower(v_nickname)) THEN
        RAISE EXCEPTION 'Nickname già in uso: scegline un altro.' USING ERRCODE = '23505';
    END IF;
    INSERT INTO public.user_accounts (nickname, password_hash, avatar_data)
    VALUES (v_nickname, crypt(p_password, gen_salt('bf', 10)), v_avatar)
    RETURNING user_id INTO v_user_id;
    INSERT INTO public.account_auth_links (auth_user_id, user_id, is_active)
    VALUES (v_auth_uid, v_user_id, true)
    ON CONFLICT (auth_user_id) DO UPDATE SET user_id = EXCLUDED.user_id, is_active = true;
    RETURN public.account_profile_json(v_user_id);
END;
$$;

CREATE OR REPLACE FUNCTION public.login_account(p_nickname TEXT, p_password TEXT)
RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER
SET search_path = pg_catalog, public, extensions
AS $$
DECLARE
    v_auth_uid UUID := auth.uid();
    v_user_id UUID;
    v_password_hash TEXT;
BEGIN
    IF v_auth_uid IS NULL THEN RAISE EXCEPTION 'Sessione Supabase non valida.' USING ERRCODE = '42501'; END IF;
    SELECT user_id, password_hash INTO v_user_id, v_password_hash
    FROM public.user_accounts WHERE lower(nickname) = lower(btrim(coalesce(p_nickname, '')));
    IF NOT FOUND OR p_password IS NULL THEN RETURN NULL; END IF;
    IF crypt(p_password, v_password_hash) <> v_password_hash THEN RETURN NULL; END IF;
    INSERT INTO public.account_auth_links (auth_user_id, user_id, is_active)
    VALUES (v_auth_uid, v_user_id, true)
    ON CONFLICT (auth_user_id) DO UPDATE SET user_id = EXCLUDED.user_id, is_active = true;
    RETURN public.account_profile_json(v_user_id);
END;
$$;

CREATE OR REPLACE FUNCTION public.current_account()
RETURNS JSONB LANGUAGE sql STABLE SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$ SELECT public.account_profile_json(public.current_user_id()); $$;

CREATE OR REPLACE FUNCTION public.logout_account()
RETURNS BOOLEAN LANGUAGE plpgsql SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
BEGIN
    DELETE FROM public.account_auth_links WHERE auth_user_id = auth.uid();
    RETURN FOUND;
END;
$$;

CREATE OR REPLACE FUNCTION public.update_account_nickname(p_nickname TEXT)
RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE v_user_id UUID := public.current_user_id(); v_nickname TEXT := public.validated_account_nickname(p_nickname);
BEGIN
    IF v_user_id IS NULL THEN RAISE EXCEPTION 'Sessione scaduta: accedi di nuovo.' USING ERRCODE = '42501'; END IF;
    IF EXISTS (SELECT 1 FROM public.user_accounts WHERE lower(nickname) = lower(v_nickname) AND user_id <> v_user_id) THEN
        RAISE EXCEPTION 'Nickname già in uso: scegline un altro.' USING ERRCODE = '23505';
    END IF;
    UPDATE public.user_accounts SET nickname = v_nickname, updated_at = now() WHERE user_id = v_user_id;
    PERFORM public.sync_account_profile(v_user_id);
    RETURN public.account_profile_json(v_user_id);
END;
$$;

CREATE OR REPLACE FUNCTION public.update_account_avatar(p_avatar_data TEXT)
RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE v_user_id UUID := public.current_user_id(); v_avatar TEXT := public.validated_account_avatar(p_avatar_data);
BEGIN
    IF v_user_id IS NULL THEN RAISE EXCEPTION 'Sessione scaduta: accedi di nuovo.' USING ERRCODE = '42501'; END IF;
    UPDATE public.user_accounts SET avatar_data = v_avatar, updated_at = now() WHERE user_id = v_user_id;
    RETURN public.account_profile_json(v_user_id);
END;
$$;

CREATE OR REPLACE FUNCTION public.change_account_password(p_current_password TEXT, p_new_password TEXT)
RETURNS BOOLEAN LANGUAGE plpgsql SECURITY DEFINER
SET search_path = pg_catalog, public, extensions
AS $$
DECLARE v_user_id UUID := public.current_user_id(); v_password_hash TEXT;
BEGIN
    IF v_user_id IS NULL THEN RAISE EXCEPTION 'Sessione scaduta: accedi di nuovo.' USING ERRCODE = '42501'; END IF;
    PERFORM public.assert_account_password(p_new_password);
    SELECT password_hash INTO v_password_hash FROM public.user_accounts WHERE user_id = v_user_id FOR UPDATE;
    IF p_current_password IS NULL OR crypt(p_current_password, v_password_hash) <> v_password_hash THEN RETURN false; END IF;
    UPDATE public.user_accounts SET password_hash = crypt(p_new_password, gen_salt('bf', 10)), updated_at = now()
    WHERE user_id = v_user_id;
    DELETE FROM public.account_auth_links WHERE user_id = v_user_id AND auth_user_id <> auth.uid();
    RETURN true;
END;
$$;

-- =====================================================================
-- Gruppi, appartenenze e proposte
-- =====================================================================

CREATE OR REPLACE FUNCTION public.is_group_member(p_group_id UUID)
RETURNS BOOLEAN LANGUAGE sql STABLE SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$ SELECT EXISTS (
    SELECT 1 FROM public.group_members
    WHERE group_id = p_group_id AND user_id = public.current_user_id()
); $$;

CREATE VIEW public.group_member_profiles
WITH (security_barrier = true) AS
SELECT
    members.group_id,
    members.user_id,
    accounts.nickname,
    accounts.avatar_data,
    members.joined_at
FROM public.group_members AS members
JOIN public.user_accounts AS accounts ON accounts.user_id = members.user_id
WHERE public.is_group_member(members.group_id);

CREATE OR REPLACE FUNCTION public.is_group_owner(p_group_id UUID)
RETURNS BOOLEAN LANGUAGE sql STABLE SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$ SELECT EXISTS (
    SELECT 1 FROM public.groups
    WHERE id = p_group_id AND owner_user_id = public.current_user_id()
); $$;

CREATE OR REPLACE FUNCTION public.create_group(
    p_name TEXT,
    p_subject_type TEXT,
    p_allow_anonymous_ratings BOOLEAN,
    p_count_anonymous_in_results BOOLEAN,
    p_categories JSONB,
    p_bonuses JSONB,
    p_score_max NUMERIC,
    p_score_step NUMERIC,
    p_logo_uri TEXT DEFAULT NULL,
    p_comments_enabled BOOLEAN DEFAULT true
)
RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    v_user_id UUID := public.current_user_id();
    v_group public.groups;
    v_code TEXT;
BEGIN
    IF v_user_id IS NULL THEN RAISE EXCEPTION 'Sessione scaduta: accedi di nuovo.' USING ERRCODE = '42501'; END IF;
    IF p_subject_type NOT IN ('REAL', 'FICTIONAL') THEN RAISE EXCEPTION 'Tipologia soggetti non valida.'; END IF;
    LOOP
        v_code := 'POORK-' || upper(substr(md5(random()::text || clock_timestamp()::text), 1, 6));
        BEGIN
            INSERT INTO public.groups (
                invite_code, name, owner_user_id, subject_type, allow_anonymous_ratings,
                count_anonymous_in_results, categories, bonuses, score_max, score_step,
                logo_uri, comments_enabled
            ) VALUES (
                v_code, btrim(p_name), v_user_id, p_subject_type, p_allow_anonymous_ratings,
                p_count_anonymous_in_results, p_categories, p_bonuses, p_score_max, p_score_step,
                p_logo_uri, p_comments_enabled
            ) RETURNING * INTO v_group;
            EXIT;
        EXCEPTION WHEN unique_violation THEN
            NULL;
        END;
    END LOOP;
    INSERT INTO public.group_members (group_id, user_id) VALUES (v_group.id, v_user_id);
    RETURN to_jsonb(v_group);
END;
$$;

CREATE OR REPLACE FUNCTION public.join_group_by_invite_code(p_invite_code TEXT)
RETURNS JSONB LANGUAGE plpgsql SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE v_user_id UUID := public.current_user_id(); v_group public.groups;
BEGIN
    IF v_user_id IS NULL THEN RAISE EXCEPTION 'Sessione scaduta: accedi di nuovo.' USING ERRCODE = '42501'; END IF;
    SELECT * INTO v_group FROM public.groups WHERE invite_code = upper(btrim(p_invite_code));
    IF NOT FOUND THEN RAISE EXCEPTION 'Codice invito non valido.' USING ERRCODE = '22023'; END IF;
    INSERT INTO public.group_members (group_id, user_id) VALUES (v_group.id, v_user_id)
    ON CONFLICT (group_id, user_id) DO NOTHING;
    RETURN to_jsonb(v_group);
END;
$$;

CREATE OR REPLACE FUNCTION public.ensure_subject_type()
RETURNS TRIGGER LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
BEGIN
    IF NEW.subject_type <> (SELECT subject_type FROM public.groups WHERE id = NEW.group_id) THEN
        RAISE EXCEPTION 'La tipologia del soggetto deve rispettare quella del gruppo.' USING ERRCODE = '22023';
    END IF;
    IF TG_OP = 'INSERT' AND NEW.created_by_user_id IS DISTINCT FROM public.current_user_id() THEN
        RAISE EXCEPTION 'Proponente non valido.' USING ERRCODE = '42501';
    END IF;
    IF TG_OP = 'UPDATE' AND NEW.created_by_user_id IS DISTINCT FROM OLD.created_by_user_id THEN
        RAISE EXCEPTION 'Il proponente del soggetto è immutabile.' USING ERRCODE = '22023';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER subjects_enforce_group_type BEFORE INSERT OR UPDATE ON public.subject_instances
FOR EACH ROW EXECUTE FUNCTION public.ensure_subject_type();

CREATE OR REPLACE FUNCTION public.enforce_group_immutable_fields()
RETURNS TRIGGER LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
BEGIN
    IF NEW.owner_user_id IS DISTINCT FROM OLD.owner_user_id
       OR NEW.subject_type IS DISTINCT FROM OLD.subject_type
       OR NEW.allow_anonymous_ratings IS DISTINCT FROM OLD.allow_anonymous_ratings
       OR NEW.count_anonymous_in_results IS DISTINCT FROM OLD.count_anonymous_in_results THEN
        RAISE EXCEPTION 'Tipologia, proprietà e impostazioni anonimato del gruppo sono immutabili.'
            USING ERRCODE = '22023';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER groups_enforce_immutable_fields BEFORE UPDATE ON public.groups
FOR EACH ROW EXECUTE FUNCTION public.enforce_group_immutable_fields();

CREATE OR REPLACE FUNCTION public.enforce_rating_rules()
RETURNS TRIGGER LANGUAGE plpgsql SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE v_group public.groups;
BEGIN
    IF NEW.user_id IS DISTINCT FROM public.current_user_id() THEN
        RAISE EXCEPTION 'Puoi salvare solo il tuo voto.' USING ERRCODE = '42501';
    END IF;
    SELECT g.* INTO v_group
    FROM public.subject_instances s JOIN public.groups g ON g.id = s.group_id
    WHERE s.id = NEW.subject_instance_id;
    IF NOT FOUND THEN RAISE EXCEPTION 'Soggetto non trovato.'; END IF;
    IF NEW.is_anonymous AND NOT v_group.allow_anonymous_ratings THEN
        RAISE EXCEPTION 'Questo gruppo non accetta votazioni anonime.' USING ERRCODE = '22023';
    END IF;
    IF NEW.is_anonymous THEN NEW.author_nickname := NULL;
    ELSE NEW.author_nickname := (SELECT nickname FROM public.user_accounts WHERE user_id = NEW.user_id);
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER ratings_enforce_rules BEFORE INSERT OR UPDATE ON public.ratings
FOR EACH ROW EXECUTE FUNCTION public.enforce_rating_rules();

-- =====================================================================
-- Row Level Security
-- =====================================================================

ALTER TABLE public.user_accounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.account_auth_links ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.account_login_attempts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.groups ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.group_members ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.subject_instances ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ratings ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE
    public.user_accounts, public.account_auth_links, public.account_login_attempts
FROM PUBLIC, anon, authenticated;

GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE
    public.groups, public.group_members, public.subject_instances, public.ratings
TO anon, authenticated;
GRANT SELECT ON public.group_member_profiles TO anon, authenticated;

CREATE POLICY groups_select ON public.groups FOR SELECT TO authenticated
USING (public.is_group_member(id));
CREATE POLICY groups_update_owner ON public.groups FOR UPDATE TO authenticated
USING (public.is_group_owner(id)) WITH CHECK (public.is_group_owner(id));

CREATE POLICY members_select ON public.group_members FOR SELECT TO authenticated
USING (public.is_group_member(group_id));
CREATE POLICY members_leave ON public.group_members FOR DELETE TO authenticated
USING (user_id = public.current_user_id());

CREATE POLICY subjects_select ON public.subject_instances FOR SELECT TO authenticated
USING (public.is_group_member(group_id));
CREATE POLICY subjects_insert_member ON public.subject_instances FOR INSERT TO authenticated
WITH CHECK (public.is_group_member(group_id) AND created_by_user_id = public.current_user_id());
CREATE POLICY subjects_update_proposer_or_owner ON public.subject_instances FOR UPDATE TO authenticated
USING (public.is_group_member(group_id) AND (created_by_user_id = public.current_user_id() OR public.is_group_owner(group_id)))
WITH CHECK (public.is_group_member(group_id) AND (created_by_user_id = public.current_user_id() OR public.is_group_owner(group_id)));
CREATE POLICY subjects_delete_proposer_or_owner ON public.subject_instances FOR DELETE TO authenticated
USING (public.is_group_member(group_id) AND (created_by_user_id = public.current_user_id() OR public.is_group_owner(group_id)));

CREATE POLICY ratings_select ON public.ratings FOR SELECT TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM public.subject_instances s
        WHERE s.id = subject_instance_id AND public.is_group_member(s.group_id)
    )
);
CREATE POLICY ratings_insert_own ON public.ratings FOR INSERT TO authenticated
WITH CHECK (
    user_id = public.current_user_id()
    AND EXISTS (
        SELECT 1 FROM public.subject_instances s
        WHERE s.id = subject_instance_id AND public.is_group_member(s.group_id)
    )
);
CREATE POLICY ratings_update_own ON public.ratings FOR UPDATE TO authenticated
USING (user_id = public.current_user_id())
WITH CHECK (user_id = public.current_user_id());

GRANT EXECUTE ON FUNCTION public.register_account(TEXT, TEXT, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.login_account(TEXT, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.current_account() TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.logout_account() TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.update_account_nickname(TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.update_account_avatar(TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.change_account_password(TEXT, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.create_group(TEXT, TEXT, BOOLEAN, BOOLEAN, JSONB, JSONB, NUMERIC, NUMERIC, TEXT, BOOLEAN) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.join_group_by_invite_code(TEXT) TO anon, authenticated;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
        IF NOT EXISTS (
            SELECT 1 FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime'
              AND schemaname = 'public'
              AND tablename = 'groups'
        ) THEN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.groups;
        END IF;
        IF NOT EXISTS (
            SELECT 1 FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime'
              AND schemaname = 'public'
              AND tablename = 'subject_instances'
        ) THEN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.subject_instances;
        END IF;
        IF NOT EXISTS (
            SELECT 1 FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime'
              AND schemaname = 'public'
              AND tablename = 'ratings'
        ) THEN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.ratings;
        END IF;
        IF NOT EXISTS (
            SELECT 1 FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime'
              AND schemaname = 'public'
              AND tablename = 'group_members'
        ) THEN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.group_members;
        END IF;
    END IF;
END $$;
