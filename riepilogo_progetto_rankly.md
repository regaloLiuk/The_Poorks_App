# Contesto di Progetto & Decisioni Architetturali — Rankly (Android)

> **Scopo del documento:** Punto di riferimento strutturato da fornire a LLM o sviluppatori per proseguire lo sviluppo dell'app **Rankly**, mantenendo piena coerenza con le decisioni funzionali, architetturali e di dominio prese in fase di design.

---

## 1. Visione e Concept dell'Applicazione
**Rankly** è un'applicazione mobile Android nativa dedicata alla valutazione numerica e commentata di persone reali (personaggi pubblici/VIP) e personaggi di fantasia (film, serie TV, libri, ecc.).

* **Obiettivo principale:** Permettere agli utenti di tenere una propria classifica personale e di creare o unirsi a classifiche condivise con gruppi di amici, discutendo i voti tramite una bacheca di note testuali (*Social Notes Wall*).
* **Scope MVP:** L'attenzione è focalizzata esclusivamente su **Classifica Personale** e **Classifiche Gruppi Amici**. La *Classifica Globale* è stata esplicitamente congelata come **Work In Progress (WIP)** per evitare complessità legate a moderazione dei contenuti, privacy e policy degli app store.

---

## 2. Evoluzione delle Scelte Tecnologiche (Decision Log)

Durante la progettazione lo stack è stato raffinato per massimizzare semplicità di manutenzione, velocità di test su emulatore e familiarità con database relazionali:

| Area | Scelta Iniziale | Scelta Intermedia | **Scelta Definitiva (MVP)** | Motivazione |
| :--- | :--- | :--- | :--- | :--- |
| **Client / Framework** | Flutter | Flutter | **Android Nativo (Kotlin + Jetpack Compose)** | Natività totale, integrazione diretta con Gradle e test immediato su più Android Virtual Device (AVD). |
| **Database** | Firebase / Supabase | MongoDB + Node.js API | **Supabase (PostgreSQL)** | Struttura relazionale familiare, zero codice backend da mantenere, SDK Kotlin nativo e sync Realtime. |
| **Autenticazione** | Standard | Zero-Login (`device_info_plus`) | **Zero-Login (UUID + Jetpack DataStore)** | Attrito zero al primo avvio: nessuna registrazione/password, identificazione tramite UUID generato localmente + nickname opzionale. |
| **Motore di Voto** | Media $(Cat_1 + Cat_2)/2 + Bonus$ | Somma $0\text{--}11$ | **Somma $0\text{--}11$ con Bonus rinominabile** | Scala intuitiva in decimi con "lode" (`+1` extra) personalizzabile. |

---

## 3. Regole di Dominio e Business Logic

### A. Navigazione Orizzontale
L'interfaccia principale utilizza un `HorizontalPager` (Jetpack Compose):
1. **Pagina 0 — Classifica Personale:** Mostra tutti i soggetti valutati dal dispositivo corrente (`device_id` locale), ordinati per punteggio decrescente.
2. **Pagina 1+ — Classifiche Gruppi Amici:** Mostra le classifiche condivise dei gruppi a cui l'utente si è unito tramite codice invito univoco (es. `RANK-99B`).

### B. Formula di Valutazione (Scala 0–11)
Ogni valutazione (`Rating`) è composta da:
* **Categoria 1:** Voto numerico da `0.0` a `5.0` (step `0.5`).
* **Categoria 2:** Voto numerico da `0.0` a `5.0` (step `0.5`).
* **Punto Bonus (Boost / Lode):** Valore booleano (`0` o `+1`) con etichetta personalizzabile dal creatore (es. *"Carisma"*, *"Effetto Wow"*, *"Stile"*).

$$\text{Punteggio Singolo} = \text{Cat}_1 + \text{Cat}_2 + \text{Bonus} \quad (\text{Range: } 0.0 \text{ – } 11.0)$$

Nelle classifiche di gruppo, il punteggio mostrato per ciascun soggetto è la **media aritmetica** dei punteggi totali assegnati dai membri del gruppo:

$$\text{Media Gruppo} = \frac{\sum_{i=1}^{N} \text{Punteggio Singolo}_i}{N}$$

### C. Coerenza delle Categorie nei Gruppi (Immutabilità)
* **Creazione nuovo soggetto (`RatingFormMode.Create`):** L'utente definisce il nome del soggetto, la tipologia (`REAL` o `FICTIONAL`) e i nomi delle due categorie + l'etichetta del punto bonus.
* **Contributo su soggetto esistente (`RatingFormMode.Contribute`):** Quando un altro membro del gruppo vota lo stesso soggetto, eredita automaticamente le due categorie e il nome del bonus in **sola lettura** (non modificabili). Questo garantisce che le medie matematiche per categoria e sul totale siano sempre omogenee.
* **Isolamento tra gruppi:** Ogni istanza di soggetto (`SubjectInstance`) è legata a uno specifico `group_id` (oppure `NULL` se creata solo nella classifica personale), evitando conflitti di etichette tra gruppi diversi.

### D. Social Notes Wall & Anonimato
* **Pagina di Riepilogo (`SubjectDetailScreen`):** Mostra il punteggio medio del gruppo, il breakdown delle medie per singola categoria e la lista cronologica di tutte le note testuali (max 280 caratteri) lasciate dai partecipanti.
* **Gestione Anonimato:** In fase di voto è presente un toggle `is_anonymous`.
  * Se `true`: nel *Notes Wall* del gruppo il nome dell'autore viene oscurato (*"Utente Anonimo"*), ma il `device_id` resta salvato sul record per consentire all'autore di modificare il proprio voto (via `UPSERT`) e di vederlo nella propria classifica personale.
  * Se `false`: viene mostrato il nickname locale salvato sul dispositivo.

---

## 4. Schema Database Relazionale (Supabase / PostgreSQL)

Il backend si basa su 3 tabelle principali e 1 vista aggregata:

1. **`groups`**:
   * `id` (UUID, PK), `invite_code` (VARCHAR, UNIQUE — es. `RANK-99B`), `name` (VARCHAR), `created_by_device_id` (VARCHAR), `created_at` (TIMESTAMPTZ).
2. **`subject_instances`**:
   * `id` (UUID, PK), `group_id` (UUID, FK nullable verso `groups.id`), `name` (VARCHAR), `subject_type` (`REAL` | `FICTIONAL`), `cat1_label` (VARCHAR), `cat2_label` (VARCHAR), `bonus_label` (VARCHAR), `created_by_device_id` (VARCHAR), `created_at` (TIMESTAMPTZ).
3. **`ratings`**:
   * `id` (UUID, PK), `subject_instance_id` (UUID, FK verso `subject_instances.id`), `device_id` (VARCHAR), `author_nickname` (VARCHAR), `is_anonymous` (BOOLEAN), `cat1_score` (NUMERIC 2,1), `cat2_score` (NUMERIC 2,1), `has_bonus` (BOOLEAN), `note` (VARCHAR 280), `updated_at` (TIMESTAMPTZ).
   * **Vincolo di unicità:** `UNIQUE (subject_instance_id, device_id)` per garantire un solo voto per dispositivo su ogni soggetto, aggiornabile tramite upsert.
4. **`group_leaderboard_view` (VIEW):**
   * Calcola lato database `total_votes`, `avg_cat1`, `avg_cat2` e `avg_total_score` raggruppando per `subject_instance_id`.

---

## 5. Stato Attuale del Progetto

Il repository `rankly-android/` contiene la base e i flussi MVP Android implementati:
* **Configurazione Gradle Kotlin DSL:** Dipendenze allineate per Kotlin 2.1, Jetpack Compose (Material 3), Jetpack DataStore, Kotlinx Serialization e `supabase-kt` (`postgrest-kt`, `realtime-kt`, `ktor-client-okhttp`).
* **Configurazione AI / Agenti (`.github/`):**
  * `copilot-instructions.md` con regole di stile e vincoli architetturali.
  * Agenti specializzati: `android-architect.agent.md` e `supabase-backend.agent.md`.
  * Skill di dominio: `rating-engine/SKILL.md` e `supabase-schema/SKILL.md`.
* **Codice Kotlin già implementato:**
  * `domain/model/RatingModels.kt` (modelli dati e logica calcolo punteggio `0–11`).
  * `data/local/UserPreferencesManager.kt` (gestione DataStore per UUID dispositivo, nickname e codici gruppo).
  * `data/remote/SupabaseClientProvider.kt` (configurazione client Supabase).
  * `MainActivity.kt` e UI Compose/MVVM con `HorizontalPager` per la classifica personale e i gruppi salvati.
  * Repository Supabase per gruppi, soggetti, voti e vista aggregata; il voto personale usa upsert per `subject_instance_id,device_id`.
  * Form di creazione/contributo, schermata dettaglio con medie e note, e UI per creare/unirsi a un gruppo.
  * Stato di caricamento/errore esplicito, nickname locale e identità UUID salvati su DataStore; preview Compose con dati mock.
  * Sottoscrizione Realtime ai cambiamenti PostgreSQL; richiede la replica abilitata nel progetto Supabase.

* **Layout aggiornato:**
  * Primo avvio con scelta completa tra creazione e ingresso in un gruppo.
  * Creazione del gruppo con nome, logo, categoria 1, categoria 2, bonus, scala e commenti.
  * Avatar personale caricabile da galleria sia in onboarding sia nella pagina Profilo.
  * Dashboard con ricercatore, filtri per soggetti Reale/Fantasia e selettore tra gruppi salvati.
  * Badge con numero di soggetti pendenti nella sezione Da Valutare.
  * Form di valutazione con campi del soggetto esistente bloccati in sola lettura e salvataggio in evidenza.
  * Social wall, dettaglio soggetto e pagine secondarie nel tema Dark-First Bento.

Per eseguire le operazioni remote occorrono `SUPABASE_URL` e `SUPABASE_ANON_KEY` in `local.properties` e le policy RLS da definire per l'installazione di destinazione. Il repository non contiene credenziali.

---

## 6. Prossimi Passi Consigliati per lo Sviluppo
1. **Configurazione Supabase:** Eseguire `supabase/schema.sql`, impostare credenziali locali, definire policy RLS coerenti con l'identità zero-login e abilitare Realtime per `ratings` e `subject_instances`.
2. **Verifica Multi-Emulatore:** Avviare due AVD nello stesso gruppo e verificare creazione, upsert, anonimato, note e aggiornamento Realtime.
3. **Test automatizzati:** Aggiungere test di unità per formula, validazione dei punteggi e trasformazioni dei dati appena configurato il source set di test.