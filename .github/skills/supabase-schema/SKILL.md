---
name: supabase-schema
description: Schema DDL PostgreSQL per Supabase, viste aggregate e vincoli per l'architettura zero-login.
---

# Skill: Schema Database Relazionale (Supabase / PostgreSQL)

Usa questo schema SQL come riferimento unico per le tabelle, i vincoli e le query dei Repository Kotlin.

```sql
-- 1. Tabella Gruppi di Amici (created_by_device_id identifica l'Amministratore del gruppo)
CREATE TABLE public.groups (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invite_code VARCHAR(12) UNIQUE NOT NULL, -- Es. "RANK-99B"
    name VARCHAR(80) NOT NULL,
    created_by_device_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 2. Istanze dei Soggetti proposti dall'Amministratore
CREATE TABLE public.subject_instances (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID REFERENCES public.groups(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    subject_type VARCHAR(20) NOT NULL CHECK (subject_type IN ('REAL', 'FICTIONAL')),
    cat1_label VARCHAR(50) NOT NULL,
    cat2_label VARCHAR(50) NOT NULL,
    bonus_label VARCHAR(50) NOT NULL DEFAULT 'Bonus',
    created_by_device_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 3. Singole Valutazioni e Note
CREATE TABLE public.ratings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subject_instance_id UUID NOT NULL REFERENCES public.subject_instances(id) ON DELETE CASCADE,
    device_id VARCHAR(64) NOT NULL,
    author_nickname VARCHAR(50),
    is_anonymous BOOLEAN NOT NULL DEFAULT false,
    cat1_score NUMERIC(2,1) NOT NULL CHECK (cat1_score >= 0.0 AND cat1_score <= 5.0),
    cat2_score NUMERIC(2,1) NOT NULL CHECK (cat2_score >= 0.0 AND cat2_score <= 5.0),
    has_bonus BOOLEAN NOT NULL DEFAULT false,
    note VARCHAR(280),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT unique_vote_per_device UNIQUE (subject_instance_id, device_id)
);

CREATE INDEX idx_subject_instances_group_id ON public.subject_instances(group_id);
CREATE INDEX idx_ratings_subject_instance_id ON public.ratings(subject_instance_id);
CREATE INDEX idx_ratings_device_id ON public.ratings(device_id);

-- 4. Vista per Classifiche di Gruppo Aggregate
CREATE OR REPLACE VIEW public.group_leaderboard_view AS
SELECT
    si.id AS subject_instance_id,
    si.group_id,
    si.name,
    si.subject_type,
    si.cat1_label,
    si.cat2_label,
    si.bonus_label,
    COUNT(r.id) AS total_votes,
    ROUND(AVG(r.cat1_score), 2) AS avg_cat1,
    ROUND(AVG(r.cat2_score), 2) AS avg_cat2,
    ROUND(AVG(r.cat1_score + r.cat2_score + CASE WHEN r.has_bonus THEN 1.0 ELSE 0.0 END), 2) AS avg_total_score
FROM public.subject_instances si
LEFT JOIN public.ratings r ON r.subject_instance_id = si.id
WHERE si.group_id IS NOT NULL
GROUP BY si.id;
```
