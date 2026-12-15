# Skill: Schema Database Relazionale (Supabase / PostgreSQL)

Il riferimento unico ed eseguibile è `supabase/schema.sql`, schema v3 nuovo e coerente per Android e PWA.
I dati delle versioni precedenti non vengono migrati.

## Identità

L'identità stabile è `public.user_accounts.user_id` (`UUID`). La sessione anonima Supabase è solo un
trasporto collegato tramite `account_auth_links`. Non esistono colonne `device_id` o
`created_by_device_id`.

## Tabelle principali

- `groups`: `owner_user_id`, `subject_type`, `allow_anonymous_ratings`,
  `count_anonymous_in_results`, categorie, bonus, scala e impostazioni.
- `group_members`: chiave primaria `(group_id, user_id)`.
- `group_member_profiles`: vista di sola lettura con nickname e avatar dell'account.
- `subject_instances`: `created_by_user_id`, `avatar_data`, `source_url`; la tipologia deve
  coincidere con quella del gruppo.
- `ratings`: `user_id`, `author_nickname` (NULL per voto anonimo), punteggi e note; vincolo unico
  `(subject_instance_id, user_id)`.
- `user_accounts`, `account_auth_links`, `account_login_attempts`: account e sessioni interne.

## Regole di permesso

- Il proprietario del gruppo è `owner_user_id` e può modificare le impostazioni del gruppo.
- Tutti i membri possono proporre soggetti.
- Il proponente o il proprietario può modificare/eliminare un soggetto.
- Ogni account può creare o aggiornare solo i propri voti.
- Il voto anonimo è consentito solo se `allow_anonymous_ratings` è vero.
- `subject_type`, `allow_anonymous_ratings` e `count_anonymous_in_results` sono immutabili.
- I nickname e gli avatar mostrati vengono dalla tabella account; il client non li imposta nelle
  partecipazioni.

## RPC

- Account: `register_account`, `login_account`, `current_account`, `logout_account`,
  `update_account_nickname`, `update_account_avatar`, `change_account_password`.
- Gruppi: `create_group`, `join_group_by_invite_code`.

## Repository

- Filtrare sempre lato database.
- Leggere i gruppi tramite `group_members.user_id`.
- Leggere i profili dei membri dalla vista `group_member_profiles`.
- Usare `onConflict = "subject_instance_id,user_id"`.
- Non usare nomi o avatar client-side per aggiornare i membri.
- Calcolare classifiche e medie nell'app, escludendo i voti anonimi quando
  `count_anonymous_in_results` è falso.
