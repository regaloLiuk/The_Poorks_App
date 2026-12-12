-- =====================================================================
--  The Poorks App — Schema Supabase / PostgreSQL (v2)
--
--  Script IDEMPOTENTE: può essere rieseguito senza errori sia su un
--  progetto nuovo sia su un database creato con la v1 (due categorie
--  fisse 0–5 + bonus +1). Nel secondo caso i dati vengono migrati
--  automaticamente preservando i punteggi totali già espressi.
--
--  Motore di voto v2 (vedi .github/skills/rating-engine/SKILL.md):
--    Voto   = media delle categorie (scala 0 .. score_max, passo score_step)
--    Totale = Voto + somma dei bonus assegnati (i bonus NON entrano nella media)
--  Classifiche e medie di gruppo sono calcolate dall'app (ScoreEngine)
--  a partire dai singoli voti: per questo non serve più una vista aggregata.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 0. La vista aggregata v1 dipende da colonne rimosse più sotto.
-- ---------------------------------------------------------------------
DROP VIEW IF EXISTS public.group_leaderboard_view;

-- ---------------------------------------------------------------------
-- 1. Gruppi (created_by_device_id identifica l'Amministratore)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.groups (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invite_code VARCHAR(12) UNIQUE NOT NULL, -- Es. "POORK-7KQ2MX"
    name VARCHAR(80) NOT NULL,
    created_by_device_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Configurazione del voto scelta dall'Amministratore alla creazione.
--   categories: array JSON di 1..5 nomi, es. ["Recitazione", "Carisma"]
--   bonuses:    array JSON di 0..3 bonus, es. [{"name": "Iconico", "value": 1}]
--   score_max:  valore massimo di ogni categoria (1..100), il minimo è sempre 0
--   score_step: passo degli slider (0.5 oppure 1)
--   logo_uri:   miniatura JPEG in formato data URI, visibile a tutti i membri
ALTER TABLE public.groups ADD COLUMN IF NOT EXISTS categories JSONB NOT NULL DEFAULT '["Categoria 1", "Categoria 2"]'::jsonb;
ALTER TABLE public.groups ADD COLUMN IF NOT EXISTS bonuses JSONB NOT NULL DEFAULT '[{"name": "Bonus", "value": 1}]'::jsonb;
ALTER TABLE public.groups ADD COLUMN IF NOT EXISTS score_max NUMERIC(4,1) NOT NULL DEFAULT 10;
ALTER TABLE public.groups ADD COLUMN IF NOT EXISTS score_step NUMERIC(2,1) NOT NULL DEFAULT 0.5;
ALTER TABLE public.groups ADD COLUMN IF NOT EXISTS logo_uri TEXT;
ALTER TABLE public.groups ADD COLUMN IF NOT EXISTS comments_enabled BOOLEAN NOT NULL DEFAULT true;

-- Migrazione v1 → v2: due categorie 0–5 sommate equivalgono a due categorie
-- 0–10 (passo 1) mediate, quindi i totali (max 10 + bonus 1 = 11) restano identici.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'groups' AND column_name = 'cat1_label'
    ) THEN
        UPDATE public.groups
        SET categories = jsonb_build_array(cat1_label, cat2_label),
            bonuses = jsonb_build_array(
                jsonb_build_object('name', COALESCE(NULLIF(bonus_label, ''), 'Bonus'), 'value', 1)
            ),
            score_max = 10,
            score_step = 1;
        ALTER TABLE public.groups DROP COLUMN cat1_label;
        ALTER TABLE public.groups DROP COLUMN IF EXISTS cat2_label;
        ALTER TABLE public.groups DROP COLUMN IF EXISTS bonus_label;
    END IF;
    -- In v1 "scale_max" indicava il totale massimo: in v2 è sostituita da score_max.
    ALTER TABLE public.groups DROP COLUMN IF EXISTS scale_max;
END $$;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'groups_scoring_chk') THEN
        ALTER TABLE public.groups ADD CONSTRAINT groups_scoring_chk CHECK (
            score_max BETWEEN 1 AND 100
            AND score_step IN (0.5, 1.0)
            AND CASE WHEN jsonb_typeof(categories) = 'array'
                     THEN jsonb_array_length(categories) BETWEEN 1 AND 5
                     ELSE false END
            AND CASE WHEN jsonb_typeof(bonuses) = 'array'
                     THEN jsonb_array_length(bonuses) <= 3
                     ELSE false END
        );
    END IF;
END $$;

-- ---------------------------------------------------------------------
-- 2. Soggetti proposti dall'Amministratore (le etichette vivono nel gruppo)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.subject_instances (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID REFERENCES public.groups(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    subject_type VARCHAR(20) NOT NULL CHECK (subject_type IN ('REAL', 'FICTIONAL')),
    created_by_device_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Contesto facoltativo mostrato sotto al nome (es. "Breaking Bad").
ALTER TABLE public.subject_instances ADD COLUMN IF NOT EXISTS subtitle VARCHAR(80);

-- v1 copiava le etichette su ogni soggetto: in v2 sono definite solo nel gruppo.
ALTER TABLE public.subject_instances DROP COLUMN IF EXISTS cat1_label;
ALTER TABLE public.subject_instances DROP COLUMN IF EXISTS cat2_label;
ALTER TABLE public.subject_instances DROP COLUMN IF EXISTS bonus_label;

-- ---------------------------------------------------------------------
-- 3. Voti e note (un voto per dispositivo e soggetto, aggiornabile via upsert)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.ratings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subject_instance_id UUID NOT NULL REFERENCES public.subject_instances(id) ON DELETE CASCADE,
    device_id VARCHAR(64) NOT NULL,
    author_nickname VARCHAR(50), -- sempre NULL per i voti anonimi
    is_anonymous BOOLEAN NOT NULL DEFAULT false,
    note VARCHAR(280),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT unique_vote_per_device UNIQUE (subject_instance_id, device_id)
);

--   scores:          array JSON allineato alle categorie del gruppo, es. [8, 9.5]
--   awarded_bonuses: indici dei bonus assegnati, es. [0]
ALTER TABLE public.ratings ADD COLUMN IF NOT EXISTS scores JSONB NOT NULL DEFAULT '[]'::jsonb;
ALTER TABLE public.ratings ADD COLUMN IF NOT EXISTS awarded_bonuses JSONB NOT NULL DEFAULT '[]'::jsonb;

-- Migrazione v1 → v2: punteggi 0–5 raddoppiati sulla scala 0–10, bonus → indice 0.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'ratings' AND column_name = 'cat1_score'
    ) THEN
        UPDATE public.ratings
        SET scores = jsonb_build_array(cat1_score * 2, cat2_score * 2),
            awarded_bonuses = CASE WHEN has_bonus THEN '[0]'::jsonb ELSE '[]'::jsonb END;
        ALTER TABLE public.ratings DROP COLUMN cat1_score;
        ALTER TABLE public.ratings DROP COLUMN IF EXISTS cat2_score;
        ALTER TABLE public.ratings DROP COLUMN IF EXISTS has_bonus;
    END IF;
END $$;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ratings_payload_chk') THEN
        ALTER TABLE public.ratings ADD CONSTRAINT ratings_payload_chk CHECK (
            jsonb_typeof(scores) = 'array' AND jsonb_typeof(awarded_bonuses) = 'array'
        );
    END IF;
END $$;

-- Anonimato: un voto anonimo conserva solo device_id (per l'upsert), mai il nickname.
UPDATE public.ratings SET author_nickname = NULL WHERE is_anonymous AND author_nickname IS NOT NULL;

-- ---------------------------------------------------------------------
-- 4. Membri dei gruppi (barra partecipanti, avatar condivisi, anonimato)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.group_members (
    group_id UUID NOT NULL REFERENCES public.groups(id) ON DELETE CASCADE,
    device_id VARCHAR(64) NOT NULL,
    nickname VARCHAR(50),        -- NULL se il membro partecipa in forma anonima
    avatar_data TEXT,            -- miniatura JPEG in data URI, NULL se anonimo
    is_anonymous BOOLEAN NOT NULL DEFAULT false,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (group_id, device_id)
);

-- Popola i membri a partire dai voti già espressi e dagli amministratori.
INSERT INTO public.group_members (group_id, device_id, nickname, is_anonymous)
SELECT DISTINCT ON (si.group_id, r.device_id)
       si.group_id,
       r.device_id,
       CASE WHEN r.is_anonymous THEN NULL ELSE r.author_nickname END,
       r.is_anonymous
FROM public.ratings r
JOIN public.subject_instances si ON si.id = r.subject_instance_id
WHERE si.group_id IS NOT NULL
ORDER BY si.group_id, r.device_id, r.updated_at DESC
ON CONFLICT (group_id, device_id) DO NOTHING;

INSERT INTO public.group_members (group_id, device_id)
SELECT g.id, g.created_by_device_id FROM public.groups g
ON CONFLICT (group_id, device_id) DO NOTHING;

-- Identità Supabase collegate all'ID stabile e codici di recupero monouso.
CREATE TABLE IF NOT EXISTS public.device_auth_links (
    auth_user_id UUID PRIMARY KEY,
    device_id VARCHAR(64) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_device_auth_links_active_device
    ON public.device_auth_links(device_id)
    WHERE is_active;

CREATE TABLE IF NOT EXISTS public.device_recovery_codes (
    code_hash VARCHAR(64) PRIMARY KEY,
    device_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    redeemed_at TIMESTAMPTZ,
    redeemed_by_auth_uid UUID,
    CONSTRAINT device_recovery_codes_hash_chk CHECK (code_hash ~ '^[0-9a-f]{64}$')
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_device_recovery_codes_active_device
    ON public.device_recovery_codes(device_id)
    WHERE redeemed_at IS NULL;

ALTER TABLE public.device_auth_links ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.device_recovery_codes ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.device_auth_links, public.device_recovery_codes
    FROM PUBLIC, anon, authenticated;

-- ---------------------------------------------------------------------
-- 5. Indici
-- ---------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_subject_instances_group_id ON public.subject_instances(group_id);
CREATE INDEX IF NOT EXISTS idx_ratings_subject_instance_id ON public.ratings(subject_instance_id);
CREATE INDEX IF NOT EXISTS idx_ratings_device_id ON public.ratings(device_id);
CREATE INDEX IF NOT EXISTS idx_group_members_device_id ON public.group_members(device_id);

-- ---------------------------------------------------------------------
-- 5b. Privilegi API
-- ---------------------------------------------------------------------
-- L'app usa esclusivamente la chiave anonima e identifica l'utente tramite
-- device_id. Le tabelle create da uno script precedente possono non avere
-- privilegi PostgREST: il grant esplicito rende la migrazione idempotente
-- e permette alla nuova tabella group_members di essere letta e aggiornata.
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE
    public.groups,
    public.subject_instances,
    public.ratings,
    public.group_members
TO anon, authenticated;

-- ---------------------------------------------------------------------
-- 5d. Row Level Security
-- ---------------------------------------------------------------------
-- Le sessioni anonime Supabase usano il ruolo authenticated. Le funzioni
-- risolvono l'identità stabile mantenendo le tabelle interne non accessibili via API.
CREATE OR REPLACE FUNCTION public.current_device_id()
RETURNS TEXT
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    current_auth_uid UUID := auth.uid();
    linked_device_id TEXT;
    linked_is_active BOOLEAN;
BEGIN
    IF current_auth_uid IS NULL THEN
        RETURN NULL;
    END IF;

    SELECT device_id, is_active
    INTO linked_device_id, linked_is_active
    FROM public.device_auth_links
    WHERE auth_user_id = current_auth_uid;

    IF FOUND THEN
        IF linked_is_active THEN
            RETURN linked_device_id;
        END IF;
        RETURN NULL;
    END IF;

    RETURN current_auth_uid::TEXT;
END;
$$;

CREATE OR REPLACE FUNCTION public.register_device_recovery_code(p_code_hash TEXT)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    current_auth_uid UUID := auth.uid();
    stable_device_id TEXT;
BEGIN
    IF current_auth_uid IS NULL THEN
        RAISE EXCEPTION 'Sessione Supabase non valida.' USING ERRCODE = '42501';
    END IF;
    IF p_code_hash IS NULL OR lower(trim(p_code_hash)) !~ '^[0-9a-f]{64}$' THEN
        RAISE EXCEPTION 'Codice di recupero non valido.' USING ERRCODE = '22023';
    END IF;

    stable_device_id := public.current_device_id();
    IF stable_device_id IS NULL THEN
        RAISE EXCEPTION 'Questa sessione del dispositivo non è più attiva.'
            USING ERRCODE = '42501';
    END IF;

    INSERT INTO public.device_auth_links (auth_user_id, device_id, is_active)
    VALUES (current_auth_uid, stable_device_id, true)
    ON CONFLICT (auth_user_id) DO UPDATE
    SET is_active = true
    WHERE device_auth_links.device_id = EXCLUDED.device_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'La sessione Supabase è associata a un altro dispositivo.'
            USING ERRCODE = '42501';
    END IF;

    UPDATE public.device_recovery_codes
    SET redeemed_at = now(),
        redeemed_by_auth_uid = current_auth_uid
    WHERE device_id = stable_device_id
      AND redeemed_at IS NULL;

    INSERT INTO public.device_recovery_codes (code_hash, device_id)
    VALUES (lower(trim(p_code_hash)), stable_device_id);

    RETURN true;
END;
$$;

CREATE OR REPLACE FUNCTION public.restore_device_identity(p_code_hash TEXT)
RETURNS TEXT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    current_auth_uid UUID := auth.uid();
    stable_device_id TEXT;
    code_redeemed_at TIMESTAMPTZ;
    code_redeemed_by UUID;
    existing_device_id TEXT;
BEGIN
    IF current_auth_uid IS NULL THEN
        RAISE EXCEPTION 'Sessione Supabase non valida.' USING ERRCODE = '42501';
    END IF;
    IF p_code_hash IS NULL OR lower(trim(p_code_hash)) !~ '^[0-9a-f]{64}$' THEN
        RAISE EXCEPTION 'Codice di recupero non valido.' USING ERRCODE = '22023';
    END IF;

    SELECT device_id, redeemed_at, redeemed_by_auth_uid
    INTO stable_device_id, code_redeemed_at, code_redeemed_by
    FROM public.device_recovery_codes
    WHERE code_hash = lower(trim(p_code_hash))
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Codice di recupero non valido o già utilizzato.'
            USING ERRCODE = '22023';
    END IF;

    IF code_redeemed_at IS NOT NULL THEN
        IF code_redeemed_by = current_auth_uid THEN
            RETURN stable_device_id;
        END IF;
        RAISE EXCEPTION 'Codice di recupero non valido o già utilizzato.'
            USING ERRCODE = '22023';
    END IF;

    SELECT device_id
    INTO existing_device_id
    FROM public.device_auth_links
    WHERE auth_user_id = current_auth_uid;

    IF FOUND AND existing_device_id <> stable_device_id THEN
        RAISE EXCEPTION 'Questa sessione Supabase è già associata a un altro dispositivo.'
            USING ERRCODE = 'P0001';
    END IF;

    UPDATE public.device_auth_links
    SET is_active = false
    WHERE device_id = stable_device_id
      AND is_active;

    INSERT INTO public.device_auth_links (auth_user_id, device_id, is_active)
    VALUES (current_auth_uid, stable_device_id, true)
    ON CONFLICT (auth_user_id) DO UPDATE
    SET device_id = EXCLUDED.device_id,
        is_active = true;

    UPDATE public.device_recovery_codes
    SET redeemed_at = now(),
        redeemed_by_auth_uid = current_auth_uid
    WHERE code_hash = lower(trim(p_code_hash));

    RETURN stable_device_id;
END;
$$;

REVOKE ALL ON FUNCTION public.current_device_id() FROM PUBLIC;
REVOKE ALL ON FUNCTION public.register_device_recovery_code(TEXT) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.restore_device_identity(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.current_device_id() TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.register_device_recovery_code(TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.restore_device_identity(TEXT) TO authenticated;

-- Membership checks use invoker rights so the row policies below can filter
-- group_members to the caller's own identity without recursive policy evaluation.
CREATE OR REPLACE FUNCTION public.is_group_member(p_group_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
    SELECT public.current_device_id() IS NOT NULL
       AND EXISTS (
           SELECT 1
           FROM public.group_members
           WHERE group_id = p_group_id
             AND device_id = public.current_device_id()
       );
$$;

CREATE OR REPLACE FUNCTION public.is_group_admin(p_group_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
    SELECT public.current_device_id() IS NOT NULL
       AND EXISTS (
           SELECT 1
           FROM public.groups
           WHERE id = p_group_id
             AND created_by_device_id = public.current_device_id()
       );
$$;

CREATE OR REPLACE FUNCTION public.is_subject_member(p_subject_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.subject_instances
        WHERE id = p_subject_id
          AND (
              public.is_group_member(group_id)
              OR public.is_group_admin(group_id)
          )
    );
$$;

REVOKE ALL ON FUNCTION public.is_group_member(UUID) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.is_group_admin(UUID) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.is_subject_member(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_group_member(UUID) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.is_group_admin(UUID) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.is_subject_member(UUID) TO anon, authenticated;

ALTER TABLE public.groups ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.subject_instances ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ratings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.group_members ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS groups_select_member ON public.groups;
CREATE POLICY groups_select_member ON public.groups
    FOR SELECT
    USING (
        public.is_group_member(id)
        OR public.is_group_admin(id)
    );

DROP POLICY IF EXISTS groups_insert_owner ON public.groups;
CREATE POLICY groups_insert_owner ON public.groups
    FOR INSERT
    WITH CHECK (created_by_device_id = public.current_device_id());

DROP POLICY IF EXISTS groups_update_admin ON public.groups;
CREATE POLICY groups_update_admin ON public.groups
    FOR UPDATE
    USING (public.is_group_admin(id))
    WITH CHECK (public.is_group_admin(id));

DROP POLICY IF EXISTS groups_delete_admin ON public.groups;
CREATE POLICY groups_delete_admin ON public.groups
    FOR DELETE
    USING (public.is_group_admin(id));

DROP POLICY IF EXISTS members_select_group ON public.group_members;
CREATE POLICY members_select_group ON public.group_members
    FOR SELECT
    USING (
        device_id = public.current_device_id()
        OR public.is_group_admin(group_id)
        OR public.is_group_member(group_id)
    );

DROP POLICY IF EXISTS members_insert_self ON public.group_members;
CREATE POLICY members_insert_self ON public.group_members
    FOR INSERT
    WITH CHECK (device_id = public.current_device_id());

DROP POLICY IF EXISTS members_update_self ON public.group_members;
CREATE POLICY members_update_self ON public.group_members
    FOR UPDATE
    USING (device_id = public.current_device_id())
    WITH CHECK (device_id = public.current_device_id());

DROP POLICY IF EXISTS members_delete_self ON public.group_members;
CREATE POLICY members_delete_self ON public.group_members
    FOR DELETE
    USING (device_id = public.current_device_id());

DROP POLICY IF EXISTS subjects_select_member ON public.subject_instances;
CREATE POLICY subjects_select_member ON public.subject_instances
    FOR SELECT
    USING (
        public.is_group_member(group_id)
        OR public.is_group_admin(group_id)
    );

DROP POLICY IF EXISTS subjects_insert_admin ON public.subject_instances;
CREATE POLICY subjects_insert_admin ON public.subject_instances
    FOR INSERT
    WITH CHECK (
        created_by_device_id = public.current_device_id()
        AND public.is_group_admin(group_id)
    );

DROP POLICY IF EXISTS subjects_update_admin ON public.subject_instances;
CREATE POLICY subjects_update_admin ON public.subject_instances
    FOR UPDATE
    USING (public.is_group_admin(group_id))
    WITH CHECK (public.is_group_admin(group_id));

DROP POLICY IF EXISTS subjects_delete_admin ON public.subject_instances;
CREATE POLICY subjects_delete_admin ON public.subject_instances
    FOR DELETE
    USING (public.is_group_admin(group_id));

DROP POLICY IF EXISTS ratings_select_member ON public.ratings;
CREATE POLICY ratings_select_member ON public.ratings
    FOR SELECT
    USING (public.is_subject_member(subject_instance_id));

DROP POLICY IF EXISTS ratings_insert_self ON public.ratings;
CREATE POLICY ratings_insert_self ON public.ratings
    FOR INSERT
    WITH CHECK (
        device_id = public.current_device_id()
        AND public.is_subject_member(subject_instance_id)
    );

DROP POLICY IF EXISTS ratings_update_self ON public.ratings;
CREATE POLICY ratings_update_self ON public.ratings
    FOR UPDATE
    USING (
        device_id = public.current_device_id()
        AND public.is_subject_member(subject_instance_id)
    )
    WITH CHECK (
        device_id = public.current_device_id()
        AND public.is_subject_member(subject_instance_id)
    );

DROP POLICY IF EXISTS ratings_delete_self ON public.ratings;
CREATE POLICY ratings_delete_self ON public.ratings
    FOR DELETE
    USING (
        device_id = public.current_device_id()
        AND public.is_subject_member(subject_instance_id)
    );

-- ---------------------------------------------------------------------
-- 5c. Ingresso tramite codice invito
-- ---------------------------------------------------------------------
-- La funzione verifica il codice prima di rendere visibile il gruppo e registra il membro
-- nella stessa transazione. L'identità viene verificata dalla sessione anonima Supabase:
-- il client non può usare un device_id diverso dal proprio UUID autenticato.
CREATE OR REPLACE FUNCTION public.join_group_by_invite_code(
    p_invite_code VARCHAR(12),
    p_nickname VARCHAR(50),
    p_avatar_data TEXT,
    p_anonymous BOOLEAN,
    p_device_id VARCHAR(64)
)
RETURNS public.groups
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    target_group public.groups;
BEGIN
    IF public.current_device_id() IS NULL
       OR public.current_device_id() <> p_device_id THEN
        RAISE EXCEPTION 'Identità Supabase non valida.'
            USING ERRCODE = '42501';
    END IF;

    SELECT *
    INTO target_group
    FROM public.groups
    WHERE invite_code = upper(trim(p_invite_code))
    LIMIT 1;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Codice invito non valido.'
            USING ERRCODE = 'P0002';
    END IF;

    INSERT INTO public.group_members (
        group_id,
        device_id,
        nickname,
        avatar_data,
        is_anonymous,
        updated_at
    )
    VALUES (
        target_group.id,
        p_device_id,
        CASE WHEN p_anonymous THEN NULL ELSE p_nickname END,
        CASE WHEN p_anonymous THEN NULL ELSE p_avatar_data END,
        p_anonymous,
        now()
    )
    ON CONFLICT (group_id, device_id) DO UPDATE
    SET nickname = EXCLUDED.nickname,
        avatar_data = EXCLUDED.avatar_data,
        is_anonymous = EXCLUDED.is_anonymous,
        updated_at = EXCLUDED.updated_at;

    RETURN target_group;
END;
$$;

REVOKE ALL ON FUNCTION public.join_group_by_invite_code(VARCHAR, VARCHAR, TEXT, BOOLEAN, VARCHAR) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.join_group_by_invite_code(VARCHAR, VARCHAR, TEXT, BOOLEAN, VARCHAR) TO anon, authenticated;

-- ---------------------------------------------------------------------
-- 6. Realtime: pubblica le modifiche delle tabelle usate dall'app.
-- ---------------------------------------------------------------------
DO $$
DECLARE
    target_table TEXT;
BEGIN
    IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime' AND NOT puballtables) THEN
        FOREACH target_table IN ARRAY ARRAY['groups', 'subject_instances', 'ratings', 'group_members'] LOOP
            IF NOT EXISTS (
                SELECT 1 FROM pg_publication_tables
                WHERE pubname = 'supabase_realtime'
                  AND schemaname = 'public'
                  AND tablename = target_table
            ) THEN
                EXECUTE format('ALTER PUBLICATION supabase_realtime ADD TABLE public.%I', target_table);
            END IF;
        END LOOP;
    END IF;
END $$;

-- Aggiorna la cache dello schema di PostgREST dopo le modifiche DDL.
NOTIFY pgrst, 'reload schema';

-- ---------------------------------------------------------------------
-- Nota sicurezza: le policy RLS sopra consentono ai membri di leggere i dati
-- del proprio gruppo, agli amministratori di gestire gruppo/soggetti e a ogni
-- utente autenticato di modificare solo i propri membri/voti.
-- ---------------------------------------------------------------------
