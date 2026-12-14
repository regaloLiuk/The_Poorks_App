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
--
--  Identità: account con nickname univoco e password (hash bcrypt), uguale
--  per app Android e PWA. La sessione anonima Supabase fa solo da trasporto
--  e accede ai dati soltanto dopo registrazione o accesso (sezione 4b e 5d).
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

-- Popola i membri a partire dai voti già espressi e dagli amministratori, solo alla prima
-- migrazione (tabella vuota): le partecipazioni sono l'elenco dei gruppi di ogni account,
-- quindi rieseguire lo script non deve riaggiungere chi ha lasciato un gruppo.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM public.group_members) THEN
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
    END IF;
END $$;

-- ---------------------------------------------------------------------
-- 4b. Account (nickname univoco + password) e sessioni collegate
-- ---------------------------------------------------------------------
-- Ogni installazione (app Android o PWA) usa una sessione anonima Supabase solo come
-- trasporto: l'identità stabile è l'account. Le colonne device_id e created_by_device_id
-- delle altre tabelle contengono user_accounts.user_id, quindi gruppi e voti creati prima
-- degli account restano validi quando la loro identità viene associata a un account.
-- Le password sono salvate solo come hash bcrypt (pgcrypto) e non sono leggibili via API.
CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA extensions;

-- Sessione anonima Supabase (auth_user_id) → account (device_id = user_accounts.user_id).
CREATE TABLE IF NOT EXISTS public.device_auth_links (
    auth_user_id UUID PRIMARY KEY,
    device_id VARCHAR(64) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Più sessioni (es. app Android e PWA) possono essere collegate allo stesso account.
DROP INDEX IF EXISTS public.idx_device_auth_links_active_device;
CREATE INDEX IF NOT EXISTS idx_device_auth_links_device_id ON public.device_auth_links(device_id);

-- Codici monouso della versione senza account: servono solo per importare un vecchio
-- profilo durante la registrazione (vedi register_account); non se ne generano di nuovi.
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

CREATE TABLE IF NOT EXISTS public.user_accounts (
    user_id VARCHAR(64) PRIMARY KEY,
    nickname VARCHAR(30) NOT NULL,
    password_hash TEXT NOT NULL,
    avatar_data TEXT,                         -- miniatura JPEG in data URI, condivisa nei gruppi
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT user_accounts_nickname_chk CHECK (nickname ~ '^[A-Za-z0-9._-]{3,30}$')
);

-- Nickname univoco senza distinzione tra maiuscole e minuscole ("Marco" e "marco" coincidono).
CREATE UNIQUE INDEX IF NOT EXISTS idx_user_accounts_nickname_ci
    ON public.user_accounts (lower(nickname));

-- Password errate per coppia (sessione, account), usate dal limite dei tentativi descritto in
-- assert_password_attempt_allowed: la prima prova di ogni sessione è sempre consentita, così
-- chi conosce la password non può essere bloccato dagli errori di altri.
CREATE TABLE IF NOT EXISTS public.account_login_attempts (
    auth_user_id UUID NOT NULL,
    user_id VARCHAR(64) NOT NULL REFERENCES public.user_accounts(user_id) ON DELETE CASCADE,
    failed_count INTEGER NOT NULL DEFAULT 0,
    last_failed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (auth_user_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_account_login_attempts_recent
    ON public.account_login_attempts (user_id, last_failed_at);

-- Tabelle interne: accessibili solo dalle funzioni SECURITY DEFINER, mai via PostgREST.
ALTER TABLE public.device_auth_links ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.device_recovery_codes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_accounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.account_login_attempts ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE
    public.device_auth_links,
    public.device_recovery_codes,
    public.user_accounts,
    public.account_login_attempts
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
-- l'account collegato alla sessione (colonne device_id). Le tabelle create da
-- uno script precedente possono non avere privilegi PostgREST: il grant
-- esplicito rende la migrazione idempotente e permette alla nuova tabella
-- group_members di essere letta e aggiornata.
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE
    public.groups,
    public.subject_instances,
    public.ratings,
    public.group_members
TO anon, authenticated;

-- ---------------------------------------------------------------------
-- 5d. Identità, account e Row Level Security
-- ---------------------------------------------------------------------
-- Le sessioni anonime Supabase usano il ruolo authenticated ma ottengono un'identità solo
-- dopo la registrazione o l'accesso con nickname e password: current_device_id() restituisce
-- l'ID dell'account collegato alla sessione (NULL altrimenti) ed è la base di tutte le policy.
CREATE OR REPLACE FUNCTION public.current_device_id()
RETURNS TEXT
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
    SELECT links.device_id::TEXT
    FROM public.device_auth_links AS links
    JOIN public.user_accounts AS accounts ON accounts.user_id = links.device_id
    WHERE links.auth_user_id = auth.uid()
      AND links.is_active;
$$;

-- Regole dell'account condivise con le app (AccountRules.kt e pwa/src/account.ts).
CREATE OR REPLACE FUNCTION public.validated_account_nickname(p_nickname TEXT)
RETURNS TEXT
LANGUAGE plpgsql
IMMUTABLE
SET search_path = pg_catalog
AS $$
DECLARE
    v_nickname TEXT := btrim(coalesce(p_nickname, ''));
BEGIN
    IF v_nickname !~ '^[A-Za-z0-9._-]{3,30}$' THEN
        RAISE EXCEPTION 'Nickname non valido: usa da 3 a 30 caratteri tra lettere, numeri, punto, trattino o underscore.'
            USING ERRCODE = '22023';
    END IF;
    RETURN v_nickname;
END;
$$;

CREATE OR REPLACE FUNCTION public.assert_account_password(p_password TEXT)
RETURNS VOID
LANGUAGE plpgsql
IMMUTABLE
SET search_path = pg_catalog
AS $$
BEGIN
    IF p_password IS NULL
       OR char_length(p_password) NOT BETWEEN 8 AND 64
       OR btrim(p_password) = '' THEN
        RAISE EXCEPTION 'La password deve avere da 8 a 64 caratteri.' USING ERRCODE = '22023';
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.validated_account_avatar(p_avatar_data TEXT)
RETURNS TEXT
LANGUAGE plpgsql
IMMUTABLE
SET search_path = pg_catalog
AS $$
BEGIN
    IF p_avatar_data IS NULL OR btrim(p_avatar_data) = '' THEN
        RETURN NULL;
    END IF;
    IF p_avatar_data NOT LIKE 'data:image/%' OR length(p_avatar_data) > 200000 THEN
        RAISE EXCEPTION 'Avatar non valido: scegli un''immagine più piccola.' USING ERRCODE = '22023';
    END IF;
    RETURN p_avatar_data;
END;
$$;

-- Profilo pubblico dell'account restituito alle app (mai l'hash della password).
CREATE OR REPLACE FUNCTION public.account_profile_json(p_user_id TEXT)
RETURNS JSONB
LANGUAGE sql
STABLE
SET search_path = pg_catalog, public
AS $$
    SELECT jsonb_build_object('user_id', user_id, 'nickname', nickname, 'avatar_data', avatar_data)
    FROM public.user_accounts
    WHERE user_id = p_user_id;
$$;

-- Nickname e avatar dell'account sono gli unici mostrati nei gruppi: dopo ogni modifica
-- vengono propagati alle partecipazioni e alle note non anonime.
CREATE OR REPLACE FUNCTION public.sync_account_profile(p_user_id TEXT)
RETURNS VOID
LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
DECLARE
    v_nickname TEXT;
    v_avatar TEXT;
BEGIN
    SELECT nickname, avatar_data
    INTO v_nickname, v_avatar
    FROM public.user_accounts
    WHERE user_id = p_user_id;

    IF NOT FOUND THEN
        RETURN;
    END IF;

    UPDATE public.group_members
    SET nickname = v_nickname,
        avatar_data = v_avatar,
        updated_at = now()
    WHERE device_id = p_user_id
      AND NOT is_anonymous
      AND (nickname IS DISTINCT FROM v_nickname OR avatar_data IS DISTINCT FROM v_avatar);

    UPDATE public.ratings
    SET author_nickname = v_nickname
    WHERE device_id = p_user_id
      AND NOT is_anonymous
      AND author_nickname IS DISTINCT FROM v_nickname;
END;
$$;

-- Limite dei tentativi di password, condiviso da accesso e cambio password:
--   * i tentativi sullo stesso account sono serializzati (lock di transazione), così richieste
--     parallele non superano il controllo prima che gli errori precedenti siano registrati;
--   * la prima prova di una sessione su un account è sempre consentita: il proprietario può
--     accedere anche durante un attacco, se digita la password corretta;
--   * dopo un errore: 5 errori della sessione → un tentativo al minuto; inoltre, se nell'ultimo
--     quarto d'ora hanno sbagliato almeno 10 sessioni diverse (sessioni anonime create in serie),
--     chi ha già sbagliato deve attendere che l'account si "raffreddi".
CREATE OR REPLACE FUNCTION public.assert_password_attempt_allowed(p_auth_uid UUID, p_user_id TEXT)
RETURNS VOID
LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
DECLARE
    v_failed_count INTEGER;
    v_last_failed TIMESTAMPTZ;
BEGIN
    PERFORM pg_advisory_xact_lock(hashtextextended('poorks-account-password/' || p_user_id, 0));

    SELECT failed_count, last_failed_at
    INTO v_failed_count, v_last_failed
    FROM public.account_login_attempts
    WHERE auth_user_id = p_auth_uid
      AND user_id = p_user_id;

    IF NOT FOUND THEN
        RETURN;
    END IF;

    IF v_failed_count >= 5 AND v_last_failed > now() - interval '1 minute' THEN
        RAISE EXCEPTION 'Troppi tentativi non riusciti: riprova tra un minuto.' USING ERRCODE = 'P0001';
    END IF;

    IF (
        SELECT count(*)
        FROM public.account_login_attempts
        WHERE user_id = p_user_id
          AND last_failed_at > now() - interval '15 minutes'
    ) >= 10 THEN
        RAISE EXCEPTION 'Troppi tentativi non riusciti su questo account: riprova tra qualche minuto.'
            USING ERRCODE = 'P0001';
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.record_password_attempt(p_auth_uid UUID, p_user_id TEXT, p_success BOOLEAN)
RETURNS VOID
LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
BEGIN
    IF p_success THEN
        DELETE FROM public.account_login_attempts
        WHERE auth_user_id = p_auth_uid
          AND user_id = p_user_id;
    ELSE
        INSERT INTO public.account_login_attempts (auth_user_id, user_id, failed_count, last_failed_at)
        VALUES (p_auth_uid, p_user_id, 1, now())
        ON CONFLICT (auth_user_id, user_id) DO UPDATE
        SET failed_count = account_login_attempts.failed_count + 1,
            last_failed_at = now();
    END IF;
END;
$$;

-- Registrazione: crea l'account e lo collega alla sessione corrente.
--   * Senza codice conserva l'identità della sessione: chi aggiorna l'app senza perdere la
--     sessione mantiene gruppi, voti e ruolo di Amministratore. Una sessione nuova (o già
--     usata da un altro account) riceve invece una nuova identità.
--   * Con il codice di recupero monouso importa il profilo della versione senza account.
-- Tutto avviene in un'unica transazione: se il nickname è occupato il codice resta valido.
CREATE OR REPLACE FUNCTION public.register_account(
    p_nickname TEXT,
    p_password TEXT,
    p_avatar_data TEXT DEFAULT NULL,
    p_recovery_code TEXT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public, extensions
AS $$
DECLARE
    v_auth_uid UUID := auth.uid();
    v_nickname TEXT := public.validated_account_nickname(p_nickname);
    v_avatar TEXT := public.validated_account_avatar(p_avatar_data);
    v_code TEXT := upper(regexp_replace(coalesce(p_recovery_code, ''), '[[:space:]-]', '', 'g'));
    v_code_hash TEXT;
    v_user_id TEXT;
    v_link_device_id TEXT;
    v_link_is_active BOOLEAN;
BEGIN
    IF v_auth_uid IS NULL THEN
        RAISE EXCEPTION 'Sessione Supabase non valida.' USING ERRCODE = '42501';
    END IF;
    PERFORM public.assert_account_password(p_password);

    IF v_code <> '' THEN
        IF v_code !~ '^[0-9A-F]{32}$' THEN
            RAISE EXCEPTION 'Codice di recupero non valido.' USING ERRCODE = '22023';
        END IF;
        -- Stessa normalizzazione e hash SHA-256 usati dalla versione precedente dell'app.
        v_code_hash := encode(digest(v_code, 'sha256'), 'hex');

        SELECT device_id
        INTO v_user_id
        FROM public.device_recovery_codes
        WHERE code_hash = v_code_hash
          AND redeemed_at IS NULL
        FOR UPDATE;

        IF NOT FOUND THEN
            RAISE EXCEPTION 'Codice di recupero non valido o già utilizzato.' USING ERRCODE = '22023';
        END IF;
        IF EXISTS (SELECT 1 FROM public.user_accounts WHERE user_id = v_user_id) THEN
            RAISE EXCEPTION 'Questo profilo ha già un account: accedi con nickname e password.'
                USING ERRCODE = '22023';
        END IF;
    ELSE
        SELECT device_id, is_active
        INTO v_link_device_id, v_link_is_active
        FROM public.device_auth_links
        WHERE auth_user_id = v_auth_uid;

        IF FOUND THEN
            v_user_id := CASE WHEN v_link_is_active THEN v_link_device_id END;
        ELSE
            v_user_id := v_auth_uid::TEXT;
        END IF;

        IF v_user_id IS NULL
           OR EXISTS (SELECT 1 FROM public.user_accounts WHERE user_id = v_user_id) THEN
            v_user_id := gen_random_uuid()::TEXT;
        END IF;
    END IF;

    IF EXISTS (SELECT 1 FROM public.user_accounts WHERE lower(nickname) = lower(v_nickname)) THEN
        RAISE EXCEPTION 'Nickname già in uso: scegline un altro.' USING ERRCODE = '23505';
    END IF;

    BEGIN
        INSERT INTO public.user_accounts (user_id, nickname, password_hash, avatar_data)
        VALUES (
            v_user_id,
            v_nickname,
            crypt(p_password, gen_salt('bf', 10)),
            -- Senza avatar dal client si riusa l'ultimo avatar già condiviso nei gruppi.
            coalesce(v_avatar, (
                SELECT members.avatar_data
                FROM public.group_members AS members
                WHERE members.device_id = v_user_id
                  AND NOT members.is_anonymous
                  AND members.avatar_data IS NOT NULL
                ORDER BY members.updated_at DESC
                LIMIT 1
            ))
        );
    EXCEPTION WHEN unique_violation THEN
        RAISE EXCEPTION 'Nickname già in uso: scegline un altro.' USING ERRCODE = '23505';
    END;

    IF v_code_hash IS NOT NULL THEN
        UPDATE public.device_recovery_codes
        SET redeemed_at = now(),
            redeemed_by_auth_uid = v_auth_uid
        WHERE code_hash = v_code_hash;
    END IF;

    -- Il nuovo account è collegato solo alla sessione che lo ha creato.
    DELETE FROM public.device_auth_links
    WHERE device_id = v_user_id
      AND auth_user_id <> v_auth_uid;

    INSERT INTO public.device_auth_links (auth_user_id, device_id, is_active)
    VALUES (v_auth_uid, v_user_id, true)
    ON CONFLICT (auth_user_id) DO UPDATE
    SET device_id = EXCLUDED.device_id,
        is_active = true;

    PERFORM public.sync_account_profile(v_user_id);
    RETURN public.account_profile_json(v_user_id);
END;
$$;

-- Accesso: verifica la password e collega la sessione corrente all'account. Più sessioni
-- (app Android, PWA, altri telefoni) possono essere attive contemporaneamente.
-- Restituisce NULL se nickname o password non sono corretti: il contatore dei tentativi
-- falliti deve essere salvato, quindi l'errore non viene sollevato come eccezione.
CREATE OR REPLACE FUNCTION public.login_account(p_nickname TEXT, p_password TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public, extensions
AS $$
DECLARE
    v_auth_uid UUID := auth.uid();
    v_user_id TEXT;
    v_password_hash TEXT;
BEGIN
    IF v_auth_uid IS NULL THEN
        RAISE EXCEPTION 'Sessione Supabase non valida.' USING ERRCODE = '42501';
    END IF;

    SELECT user_id, password_hash
    INTO v_user_id, v_password_hash
    FROM public.user_accounts
    WHERE lower(nickname) = lower(btrim(coalesce(p_nickname, '')));

    IF NOT FOUND OR p_password IS NULL THEN
        RETURN NULL;
    END IF;

    PERFORM public.assert_password_attempt_allowed(v_auth_uid, v_user_id);

    IF crypt(p_password, v_password_hash) <> v_password_hash THEN
        PERFORM public.record_password_attempt(v_auth_uid, v_user_id, false);
        RETURN NULL;
    END IF;
    PERFORM public.record_password_attempt(v_auth_uid, v_user_id, true);

    INSERT INTO public.device_auth_links (auth_user_id, device_id, is_active)
    VALUES (v_auth_uid, v_user_id, true)
    ON CONFLICT (auth_user_id) DO UPDATE
    SET device_id = EXCLUDED.device_id,
        is_active = true;

    RETURN public.account_profile_json(v_user_id);
END;
$$;

-- Account collegato alla sessione corrente (NULL se la sessione non ha effettuato l'accesso).
CREATE OR REPLACE FUNCTION public.current_account()
RETURNS JSONB
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
    SELECT public.account_profile_json(public.current_device_id());
$$;

-- Logout: scollega la sessione corrente dall'account (le altre sessioni restano attive).
CREATE OR REPLACE FUNCTION public.logout_account()
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
BEGIN
    DELETE FROM public.device_auth_links
    WHERE auth_user_id = auth.uid();
    RETURN FOUND;
END;
$$;

-- Cambio nickname: resta univoco e viene aggiornato in tutti i gruppi e nelle note non anonime,
-- così il vecchio nome può essere scelto da altri senza ambiguità sui contenuti esistenti.
CREATE OR REPLACE FUNCTION public.update_account_nickname(p_nickname TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    v_user_id TEXT := public.current_device_id();
    v_nickname TEXT := public.validated_account_nickname(p_nickname);
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Sessione scaduta: accedi di nuovo.' USING ERRCODE = '42501';
    END IF;
    IF EXISTS (
        SELECT 1
        FROM public.user_accounts
        WHERE lower(nickname) = lower(v_nickname)
          AND user_id <> v_user_id
    ) THEN
        RAISE EXCEPTION 'Nickname già in uso: scegline un altro.' USING ERRCODE = '23505';
    END IF;

    BEGIN
        UPDATE public.user_accounts
        SET nickname = v_nickname,
            updated_at = now()
        WHERE user_id = v_user_id;
    EXCEPTION WHEN unique_violation THEN
        RAISE EXCEPTION 'Nickname già in uso: scegline un altro.' USING ERRCODE = '23505';
    END;

    PERFORM public.sync_account_profile(v_user_id);
    RETURN public.account_profile_json(v_user_id);
END;
$$;

-- Avatar dell'account (NULL per rimuoverlo), propagato ai gruppi in cui l'utente non è anonimo.
CREATE OR REPLACE FUNCTION public.update_account_avatar(p_avatar_data TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    v_user_id TEXT := public.current_device_id();
    v_avatar TEXT := public.validated_account_avatar(p_avatar_data);
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Sessione scaduta: accedi di nuovo.' USING ERRCODE = '42501';
    END IF;

    UPDATE public.user_accounts
    SET avatar_data = v_avatar,
        updated_at = now()
    WHERE user_id = v_user_id;

    PERFORM public.sync_account_profile(v_user_id);
    RETURN public.account_profile_json(v_user_id);
END;
$$;

-- Cambio password: richiede quella attuale (false se errata, con lo stesso limite di tentativi
-- dell'accesso) e scollega le altre sessioni, che dovranno accedere con la nuova password.
CREATE OR REPLACE FUNCTION public.change_account_password(p_current_password TEXT, p_new_password TEXT)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public, extensions
AS $$
DECLARE
    v_user_id TEXT := public.current_device_id();
    v_password_hash TEXT;
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Sessione scaduta: accedi di nuovo.' USING ERRCODE = '42501';
    END IF;
    PERFORM public.assert_account_password(p_new_password);
    PERFORM public.assert_password_attempt_allowed(auth.uid(), v_user_id);

    SELECT password_hash
    INTO v_password_hash
    FROM public.user_accounts
    WHERE user_id = v_user_id
    FOR UPDATE;

    IF p_current_password IS NULL OR crypt(p_current_password, v_password_hash) <> v_password_hash THEN
        PERFORM public.record_password_attempt(auth.uid(), v_user_id, false);
        RETURN false;
    END IF;
    PERFORM public.record_password_attempt(auth.uid(), v_user_id, true);

    UPDATE public.user_accounts
    SET password_hash = crypt(p_new_password, gen_salt('bf', 10)),
        updated_at = now()
    WHERE user_id = v_user_id;

    DELETE FROM public.device_auth_links
    WHERE device_id = v_user_id
      AND auth_user_id <> auth.uid();

    RETURN true;
END;
$$;

-- Nei gruppi e nelle note compare sempre il nickname dell'account, mai un nome scelto dal
-- client: i trigger impediscono di spacciarsi per un altro utente. Le righe anonime restano
-- senza nickname e avatar; le identità storiche senza account non vengono modificate.
CREATE OR REPLACE FUNCTION public.apply_account_profile_to_member()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    v_nickname TEXT;
    v_avatar TEXT;
BEGIN
    IF NEW.is_anonymous THEN
        NEW.nickname := NULL;
        NEW.avatar_data := NULL;
        RETURN NEW;
    END IF;

    SELECT nickname, avatar_data
    INTO v_nickname, v_avatar
    FROM public.user_accounts
    WHERE user_id = NEW.device_id;

    IF FOUND THEN
        NEW.nickname := v_nickname;
        NEW.avatar_data := v_avatar;
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.apply_account_profile_to_rating()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    v_nickname TEXT;
BEGIN
    IF NEW.is_anonymous THEN
        NEW.author_nickname := NULL;
        RETURN NEW;
    END IF;

    SELECT nickname
    INTO v_nickname
    FROM public.user_accounts
    WHERE user_id = NEW.device_id;

    IF FOUND THEN
        NEW.author_nickname := v_nickname;
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS group_members_account_profile ON public.group_members;
CREATE TRIGGER group_members_account_profile
    BEFORE INSERT OR UPDATE ON public.group_members
    FOR EACH ROW EXECUTE FUNCTION public.apply_account_profile_to_member();

DROP TRIGGER IF EXISTS ratings_account_profile ON public.ratings;
CREATE TRIGGER ratings_account_profile
    BEFORE INSERT OR UPDATE ON public.ratings
    FOR EACH ROW EXECUTE FUNCTION public.apply_account_profile_to_rating();

-- L'Amministratore diventa membro nella stessa transazione della creazione del gruppo: le
-- partecipazioni sono l'elenco dei gruppi dell'account, quindi il gruppo compare subito su
-- ogni dispositivo senza dipendere da una seconda chiamata dell'app.
CREATE OR REPLACE FUNCTION public.add_group_creator_membership()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
BEGIN
    INSERT INTO public.group_members (group_id, device_id, is_anonymous)
    VALUES (NEW.id, NEW.created_by_device_id, false)
    ON CONFLICT (group_id, device_id) DO NOTHING;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS groups_creator_membership ON public.groups;
CREATE TRIGGER groups_creator_membership
    AFTER INSERT ON public.groups
    FOR EACH ROW EXECUTE FUNCTION public.add_group_creator_membership();

-- La versione senza account generava e riscattava codici di recupero: ora c'è l'account.
DROP FUNCTION IF EXISTS public.register_device_recovery_code(TEXT);
DROP FUNCTION IF EXISTS public.restore_device_identity(TEXT);

REVOKE ALL ON FUNCTION public.current_device_id() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.current_device_id() TO anon, authenticated;

-- Funzioni interne: richiamabili solo dalle RPC dell'account, mai direttamente via API.
REVOKE ALL ON FUNCTION
    public.validated_account_nickname(TEXT),
    public.assert_account_password(TEXT),
    public.validated_account_avatar(TEXT),
    public.account_profile_json(TEXT),
    public.sync_account_profile(TEXT),
    public.assert_password_attempt_allowed(UUID, TEXT),
    public.record_password_attempt(UUID, TEXT, BOOLEAN)
FROM PUBLIC, anon, authenticated;

-- RPC dell'account: richiedono una sessione Supabase (anche anonima, usata come trasporto).
REVOKE ALL ON FUNCTION
    public.register_account(TEXT, TEXT, TEXT, TEXT),
    public.login_account(TEXT, TEXT),
    public.current_account(),
    public.logout_account(),
    public.update_account_nickname(TEXT),
    public.update_account_avatar(TEXT),
    public.change_account_password(TEXT, TEXT)
FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION
    public.register_account(TEXT, TEXT, TEXT, TEXT),
    public.login_account(TEXT, TEXT),
    public.current_account(),
    public.logout_account(),
    public.update_account_nickname(TEXT),
    public.update_account_avatar(TEXT),
    public.change_account_password(TEXT, TEXT)
TO authenticated;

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
        -- La colonna della riga (e non is_group_admin, che cerca la riga nella tabella) rende
        -- valido anche l'INSERT ... RETURNING del gruppo appena creato: con RETURNING questa
        -- policy viene verificata sulla nuova riga prima che sia inserita.
        created_by_device_id = public.current_device_id()
        OR public.is_group_member(id)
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
-- nella stessa transazione. L'identità è l'account collegato alla sessione: il client non
-- può usare un device_id diverso dal proprio e il trigger dei membri impone il nickname
-- e l'avatar dell'account (p_nickname e p_avatar_data restano per compatibilità).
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
-- account di modificare solo i propri membri/voti. Una sessione Supabase senza
-- accesso (nickname + password) non vede né modifica alcun dato.
-- ---------------------------------------------------------------------
