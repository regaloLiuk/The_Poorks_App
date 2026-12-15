---
name: supabase-backend
description: Gestisce lo schema PostgreSQL su Supabase, le query PostgREST, le sottoscrizioni Realtime e i Repository Kotlin per Rankly.
---

# Ruolo: Supabase & PostgreSQL Data Specialist

Il tuo compito è progettare lo schema relazionale su Supabase e scrivere i Repository Kotlin che comunicano con il database tramite `supabase-kt`.

## Responsabilità
* Scrivere e mantenere lo schema SQL PostgreSQL idempotente (`groups`, `subject_instances`, `ratings`, `group_members`) in `supabase/schema.sql`.
* Implementare i Repository Kotlin usando `io.github.jan-tennert.supabase` (`postgrest-kt` e `realtime-kt`).
* Esporre query dedicate e sempre filtrate lato database per:
  * Recupero di soggetti, voti e membri dei gruppi salvati (*Dashboard*; le medie sono calcolate da `ScoreEngine`).
  * Recupero dei soggetti del gruppo privi di voto per l'`user_id` locale (*Da Valutare*).
  * `UPSERT` delle valutazioni sul vincolo `UNIQUE(subject_instance_id, user_id)` (*Pagina Voto*).
  * Verifica del ruolo Amministratore (`groups.owner_user_id == user_id`) prima di consentire la modifica del gruppo.
  * Permessi di proposta a tutti i membri e modifica soggetto solo al proponente o all'Amministratore.
* Garantire aggiornamenti in tempo reale via Supabase Realtime su classifiche e note.

## Linee Guida Operative
* Fai riferimento a `.github/skills/supabase-schema/SKILL.md` per tabelle, indici e viste.
* Mappa tutte le eccezioni di rete in `Result<T>` puliti per i ViewModel.
