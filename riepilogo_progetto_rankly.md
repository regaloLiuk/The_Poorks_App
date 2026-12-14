# Contesto di Progetto & Decisioni Architetturali — The Poorks App (Rankly, Android)

> **Scopo del documento:** Punto di riferimento strutturato da fornire a LLM o sviluppatori per proseguire lo sviluppo di **The Poorks App** (nome in codice *Rankly*, package `com.rankly.app`), mantenendo piena coerenza con le decisioni funzionali, architetturali e di dominio prese in fase di design.

---

## 1. Visione e Concept dell'Applicazione
**The Poorks App** è un'applicazione mobile Android nativa dedicata alla valutazione numerica e commentata di persone reali (personaggi pubblici/VIP) e personaggi di fantasia (film, serie TV, libri, ecc.) all'interno di gruppi di amici.

* **Obiettivo principale:** Creare o unirsi a classifiche condivise con gruppi di amici, discutendo i voti tramite una bacheca di note testuali (*Social Notes Wall*), e consultare i propri voti personali.
* **Scope MVP:** **Classifiche dei Gruppi Amici** e **voti personali** (nel Profilo). La *Classifica Globale* resta congelata come **Work In Progress (WIP)** per evitare complessità legate a moderazione dei contenuti, privacy e policy degli app store.

---

## 2. Evoluzione delle Scelte Tecnologiche (Decision Log)

| Area | Scelta Iniziale | Scelta Intermedia | **Scelta Definitiva (MVP)** | Motivazione |
| :--- | :--- | :--- | :--- | :--- |
| **Client / Framework** | Flutter | Flutter | **Android Nativo (Kotlin + Jetpack Compose)** | Natività totale, integrazione diretta con Gradle e test immediato su più AVD. |
| **Database** | Firebase / Supabase | MongoDB + Node.js API | **Supabase (PostgreSQL)** | Struttura relazionale familiare, zero codice backend, SDK Kotlin nativo e sync Realtime. |
| **Autenticazione** | Standard | Zero-Login (UUID + Jetpack DataStore) | **Account leggero: nickname univoco + password** (hash bcrypt su Supabase, sessione anonima solo come trasporto) | Lo zero-login perdeva identità, voti e ruolo di Amministratore a ogni reinstallazione (es. aggiornamento dell'APK) e separava app Android e PWA: con l'account l'utente rientra ovunque, senza email. |
| **Motore di Voto** | Media $(Cat_1 + Cat_2)/2 + Bonus$ | Somma $0\text{--}11$ a due categorie fisse | **Media di 1–5 categorie su scala configurabile + bonus configurabili fuori media** | Ogni gruppo sceglie categorie, scala e bonus; i bonus restano "lode" e non diluiscono il voto. |
| **Identità visiva** | — | Dark Bento lime/viola | **Dark-First Bento con la palette del logo** (navy, rosa, oro/arancio) | Coerenza con il nome *The Poorks App* e con l'icona del maialino. |

---

## 3. Regole di Dominio e Business Logic

### A. Navigazione
Bottom Bar flottante con cinque ingressi: **Classifica** (Dashboard del gruppo selezionato, con selettore tra i gruppi salvati), **Da votare** (badge con i soggetti pendenti), **`+`** centrale (l'Amministratore propone un soggetto, il Valutatore apre il primo soggetto da votare), **Gruppo** e **Profilo** (con "I miei voti"). Le destinazioni secondarie (dettaglio, Pagina Voto, gestione gruppo, nuovo gruppo) sono uno stack salvabile che sopravvive alla rotazione.

### B. Formula di Valutazione
Configurazione scelta dall'Amministratore alla creazione del gruppo:
* **Categorie:** da 1 a 5, tutte sulla scala `0 .. scoreMax` (intero da 1 a 100) con passo `0,5` o `1`.
* **Bonus (Lode):** da 0 a 3, ognuno con nome (es. *"Iconico"*, *"Plot Twist"*) e valore (es. `+1`).

$$\text{Voto} = \frac{\sum_{c=1}^{C} \text{Categoria}_c}{C} \qquad \text{Totale} = \text{Voto} + \sum \text{Bonus assegnati}$$

I bonus **non fanno media** con il voto: si sommano dopo. Esempio con scala 0–10: Recitazione 8, Carisma 9, "Iconico" +1 → Voto 8,5 e Totale 9,5 su 11.
Nelle classifiche di gruppo il punteggio di un soggetto è la **media aritmetica dei Totali** dei membri; la UI mostra anche la media del voto base, la media di ogni categoria e la percentuale di ciascun bonus. Il voto base è la somma delle categorie. Il calcolo è in `domain/ScoreEngine.kt` (testato con JUnit).

### C. Coerenza delle Categorie nei Gruppi (Immutabilità)
* **Categorie e bonus vivono nel gruppo:** tutti i soggetti del gruppo usano le stesse etichette, quindi le medie sono sempre omogenee.
* **Creazione nuovo soggetto (`RatingFormMode.Create`, solo Amministratore):** nome, contesto facoltativo e tipologia (`REAL` / `FICTIONAL`) + primo voto.
* **Contributo su soggetto esistente (`RatingFormMode.Contribute`):** nome, tipologia, categorie e bonus sono in **sola lettura**.
* **Blocco della struttura:** dopo il primo voto del gruppo non si possono più cambiare numero di categorie, scala, passo, numero o valore dei bonus; i nomi restano rinominabili dall'Amministratore.

### D. Social Notes Wall, Membri & Anonimato
* **Pagina di Riepilogo:** Totale medio del gruppo, medie per categoria, frequenza dei bonus, il proprio voto e la lista cronologica delle note (max 280 caratteri, disattivabili dall'Amministratore).
* **Voto anonimo:** il nome è oscurato (*"Utente Anonimo"*, avatar generico) e su database resta solo il `device_id` (ID dell'account, mai il nickname) per consentire l'upsert e le statistiche personali.
* **Membri (`group_members`):** chi crea o entra in un gruppo viene registrato con il nickname univoco e l'avatar dell'account (imposti dal database); chi entra "come votante anonimo" non condivide né nickname né avatar e vota in anonimo di default. Le partecipazioni sono anche l'elenco dei gruppi dell'account su ogni dispositivo.

### E. Account
* **Registrazione e accesso** con nickname univoco (3–30 caratteri tra lettere, numeri, `.`, `_`, `-`, senza distinzione tra maiuscole e minuscole) e password (8–64 caratteri), su app Android e PWA. Il nickname si cambia dal Profilo restando univoco e viene aggiornato in gruppi e note.
* **Sicurezza:** password solo come hash bcrypt nella tabella interna `user_accounts`; RPC `SECURITY DEFINER`; limite dei tentativi per sessione e per account (la prima prova di una sessione è sempre consentita, così il proprietario non può essere bloccato da altri); il cambio password scollega gli altri dispositivi.
* **Migrazione:** la registrazione conserva gruppi e voti della sessione della versione senza account oppure li importa con il vecchio codice di recupero.

---

## 4. Schema Database Relazionale (Supabase / PostgreSQL)

Lo script `supabase/schema.sql` è idempotente e migra automaticamente un database v1. Tabelle:

1. **`groups`**: `id`, `invite_code` (UNIQUE, es. `POORK-7KQ2MX`), `name`, `created_by_device_id`, `categories` (JSONB), `bonuses` (JSONB `{name, value}`), `score_max`, `score_step`, `logo_uri` (miniatura data URI), `comments_enabled`, `created_at`.
2. **`subject_instances`**: `id`, `group_id`, `name`, `subtitle`, `subject_type` (`REAL` | `FICTIONAL`), `created_by_device_id`, `created_at`.
3. **`ratings`**: `id`, `subject_instance_id`, `device_id`, `author_nickname` (NULL se anonimo), `is_anonymous`, `scores` (JSONB allineato alle categorie), `awarded_bonuses` (JSONB con gli indici), `note`, `updated_at`; vincolo `UNIQUE (subject_instance_id, device_id)` per l'upsert.
4. **`group_members`**: `group_id`, `device_id`, `nickname`, `avatar_data`, `is_anonymous`, `joined_at`, `updated_at`; chiave primaria `(group_id, device_id)`.
5. **Account (interne, solo via RPC)**: `user_accounts` (`user_id`, `nickname` univoco, `password_hash`, `avatar_data`), `device_auth_links` (sessione anonima → account), `account_login_attempts` e `device_recovery_codes` (solo per importare profili della versione senza account).

La vista `group_leaderboard_view` della v1 è stata rimossa: classifiche e medie sono calcolate nell'app.

---

## 5. Stato Attuale del Progetto

* **Gradle Kotlin DSL** con version catalog: Kotlin 2.1, Compose BOM (Material 3 + icone core), DataStore, Kotlinx Serialization, `supabase-kt` (Auth + Postgrest + Realtime), JUnit per i test di dominio.
* **Dominio:** `ScoreEngine` (formula, arrotondamento al passo, statistiche, classifica), `GroupRules` (validazione e blocco struttura), `MemberResolver` (membri e anonimato), formattatori in italiano.
* **Dati:** repository con query sempre filtrate (`eq` / `isIn`), upsert su voti e membri, `ImageCodec` per miniature di avatar e logo leggibili da tutti i membri e persistenti dopo il riavvio.
* **ViewModel:** unico `StateFlow<RanklyUiState>`, ricariche serializzate e accorpate, esiti delle operazioni consumabili (snackbar + navigazione), Realtime con chiusura corretta del canale.
* **UI (Dark-First Bento, palette del logo):** accesso/registrazione con account (anche importazione del profilo della versione precedente); onboarding/creazione gruppo con editor di categorie, scala e bonus; Dashboard con podio, statistiche, ricerca e filtri; Da votare; Pagina Voto con totale live e Social Notes Wall; riepilogo soggetto con medie ed eliminazione (Admin); Gruppo con codice copiabile/condivisibile, regole, membri e partecipazione anonima; Profilo con nickname univoco, cambio password, uscita, statistiche e "I miei voti". Edge-to-edge, gestione tastiera e preview con dati mock.

Per eseguire le operazioni remote servono `SUPABASE_URL` e `SUPABASE_ANON_KEY` in `local.properties` (vedi `local.properties.example`). Il repository non contiene credenziali.

---

## 6. Prossimi Passi Consigliati per lo Sviluppo
1. **Configurazione Supabase:** eseguire `supabase/schema.sql` (account, RPC e policy RLS basate sull'account collegato alla sessione) e impostare le credenziali locali.
2. **Verifica Multi-Emulatore:** due AVD nello stesso gruppo per verificare creazione, upsert, anonimato, note, blocco della struttura e aggiornamento Realtime.
3. **Evoluzioni:** rigenerazione del codice invito, rimozione membri da parte dell'Amministratore, immagini dei soggetti.
