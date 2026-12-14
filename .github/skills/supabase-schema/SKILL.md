---
name: supabase-schema
description: Schema PostgreSQL per Supabase (v2), vincoli, tabella membri, account con nickname univoco e password e relative RPC.
---

# Skill: Schema Database Relazionale (Supabase / PostgreSQL)

Il riferimento unico ed eseguibile è `supabase/schema.sql`: script **idempotente** che crea lo schema v2 su un
progetto nuovo oppure migra un database v1 (due categorie fisse) preservando i totali già espressi.

Le colonne `device_id` / `created_by_device_id` contengono l'**ID dell'account** (`user_accounts.user_id`),
lo stesso per app Android e PWA. La sessione anonima Supabase è solo un trasporto: `public.current_device_id()`
restituisce l'ID dell'account collegato alla sessione (NULL se non è stato effettuato l'accesso) ed è la base
di tutte le policy RLS.

## Tabelle

```sql
-- 1. Gruppi: created_by_device_id identifica l'Amministratore; la configurazione di voto vive qui.
public.groups (
    id UUID PRIMARY KEY,
    invite_code VARCHAR(12) UNIQUE NOT NULL,      -- es. "POORK-7KQ2MX"
    name VARCHAR(80) NOT NULL,
    created_by_device_id VARCHAR(64) NOT NULL,
    categories JSONB NOT NULL,                    -- ["Recitazione", "Carisma"]  (1..5)
    bonuses JSONB NOT NULL,                       -- [{"name": "Iconico", "value": 1}]  (0..3)
    score_max NUMERIC(4,1) NOT NULL,              -- 1..100, il minimo è sempre 0
    score_step NUMERIC(2,1) NOT NULL,             -- 0.5 oppure 1
    logo_uri TEXT,                                -- miniatura JPEG in data URI
    comments_enabled BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
)

-- 2. Soggetti proposti dall'Amministratore (nessuna etichetta copiata: derivano dal gruppo).
public.subject_instances (
    id UUID PRIMARY KEY,
    group_id UUID REFERENCES public.groups(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    subtitle VARCHAR(80),                         -- contesto facoltativo, es. "Breaking Bad"
    subject_type VARCHAR(20) NOT NULL CHECK (subject_type IN ('REAL', 'FICTIONAL')),
    created_by_device_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
)

-- 3. Voti e note: un voto per dispositivo e soggetto, aggiornato via upsert.
public.ratings (
    id UUID PRIMARY KEY,
    subject_instance_id UUID NOT NULL REFERENCES public.subject_instances(id) ON DELETE CASCADE,
    device_id VARCHAR(64) NOT NULL,
    author_nickname VARCHAR(50),                  -- sempre NULL se is_anonymous
    is_anonymous BOOLEAN NOT NULL,
    scores JSONB NOT NULL,                        -- [8, 9.5] allineato alle categorie
    awarded_bonuses JSONB NOT NULL,               -- [0] indici dei bonus assegnati
    note VARCHAR(280),
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT unique_vote_per_device UNIQUE (subject_instance_id, device_id)
)

-- 4. Membri: partecipanti visibili anche prima del primo voto, con avatar condiviso.
--    Sono anche l'elenco ufficiale dei gruppi di ogni account (app e PWA): la riga dell'Amministratore
--    viene creata da un trigger insieme al gruppo e lasciare un gruppo significa eliminarla.
public.group_members (
    group_id UUID REFERENCES public.groups(id) ON DELETE CASCADE,
    device_id VARCHAR(64),
    nickname VARCHAR(50),                         -- NULL se anonimo, altrimenti imposto dal nickname dell'account
    avatar_data TEXT,                             -- miniatura JPEG in data URI, NULL se anonimo
    is_anonymous BOOLEAN NOT NULL,
    joined_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (group_id, device_id)
)

-- 5. Account (tabelle interne, nessun accesso via PostgREST: solo tramite RPC SECURITY DEFINER).
public.user_accounts (
    user_id VARCHAR(64) PRIMARY KEY,              -- valore delle colonne device_id
    nickname VARCHAR(30) NOT NULL,                -- ^[A-Za-z0-9._-]{3,30}$, univoco su lower(nickname)
    password_hash TEXT NOT NULL,                  -- bcrypt (pgcrypto), mai restituito
    avatar_data TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
)
public.device_auth_links (auth_user_id UUID PRIMARY KEY, device_id VARCHAR(64), is_active BOOLEAN, created_at)
public.account_login_attempts (auth_user_id UUID, user_id VARCHAR(64), failed_count INTEGER, last_failed_at, PRIMARY KEY (auth_user_id, user_id))
public.device_recovery_codes (...)                -- codici della versione senza account, usati solo per importare un profilo
```

La policy di lettura di `groups` usa `created_by_device_id = current_device_id()` (colonna della riga) e non
`is_group_admin(id)`: con `INSERT … RETURNING` la policy SELECT viene verificata sulla nuova riga prima
dell'inserimento, quando una sottoquery sulla tabella non la troverebbe ancora.

## RPC dell'account
* `register_account(p_nickname, p_password, p_avatar_data, p_recovery_code)` → profilo JSON: conserva l'identità della sessione (dati della versione senza account) oppure importa quella del codice di recupero.
* `login_account(p_nickname, p_password)` → profilo JSON oppure `NULL` se le credenziali sono errate (il contatore dei tentativi deve essere salvato, quindi niente eccezione). Limite tentativi (`assert_password_attempt_allowed`): tentativi serializzati per account, prima prova di ogni sessione sempre consentita, poi 5 errori della sessione → un tentativo al minuto e attesa se almeno 10 sessioni hanno sbagliato nell'ultimo quarto d'ora.
* `current_account()`, `logout_account()`, `update_account_nickname(p_nickname)`, `update_account_avatar(p_avatar_data)`, `change_account_password(p_current_password, p_new_password)` (`false` se la password attuale è errata; scollega le altre sessioni).
* I trigger su `group_members` e `ratings` impongono nickname e avatar dell'account nelle righe non anonime: il client non può mostrare un nome diverso dal proprio.

## Regole per i Repository Kotlin
* Filtrare sempre lato database (`eq`, `isIn` su gruppo, soggetti o account): non scaricare mai l'intera tabella.
* I gruppi dell'account si leggono dalle partecipazioni (`group_members` filtrato per `device_id`), mai solo dai codici salvati in locale.
* Upsert dei voti con `onConflict = "subject_instance_id,device_id"`, dei membri con `onConflict = "group_id,device_id"`.
* I DTO di insert/upsert non devono avere valori di default: la serializzazione di supabase-kt li ometterebbe e PostgREST non aggiornerebbe quelle colonne.
* Classifiche e medie si calcolano nell'app con `ScoreEngine` (la vista `group_leaderboard_view` della v1 è stata rimossa).
* Realtime è abilitato dallo script su `groups`, `subject_instances`, `ratings` e `group_members`.
