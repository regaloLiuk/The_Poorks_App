# Rankly (Android)

Applicazione Android nativa per la valutazione numerica di persone reali (personaggi pubblici) e personaggi di fantasia (film, serie TV, libri), con classifiche personali e condivise tra gruppi di amici.

## Funzionalità Principali

* **Navigazione Orizzontale (`HorizontalPager`):**
  * **Classifica Personale:** Elenco dei soggetti valutati localmente dal dispositivo, ordinati per punteggio decrescente.
  * **Classifiche Gruppi Amici:** Tabelle condivise in tempo reale dove il punteggio di ogni soggetto è la media aritmetica dei voti dei membri. Accesso tramite codice invito univoco (es. `RANK-99B`).
  * **Classifica Globale:** *Work In Progress (WIP)* — rinviata a sviluppi futuri per gestione moderazione e policy degli store.
* **Sistema di Valutazione (0–11):**
  * **Categoria 1:** Voto da `0.0` a `5.0` (step `0.5`).
  * **Categoria 2:** Voto da `0.0` a `5.0` (step `0.5`).
  * **Punto Bonus:** Valore booleano (`0` o `+1`) con etichetta personalizzabile (es. *"Carisma"*, *"Effetto Wow"*, *"Lode"*).
  * **Coerenza nei Gruppi:** Le etichette delle due categorie e del bonus sono modificabili solo in fase di creazione del soggetto; chi vota successivamente lo stesso soggetto nel gruppo eredita le etichette in sola lettura.
* **Social Notes Wall:** Pagina di riepilogo per ogni soggetto con lo storico delle note testuali lasciate dai membri del gruppo e breakdown dei punteggi.
* **Zero-Login & Anonimato:** Nessuna registrazione richiesta. Identificazione tramite ID univoco del dispositivo + nickname locale opzionale. Possibilità di inviare voti e note in modalità anonima.

## Flussi implementati

* La classifica personale mostra i voti del dispositivo corrente, inclusi quelli anonimi contrassegnati come **Voto Anonimo**.
* I codici gruppo salvati su DataStore alimentano le pagine del `HorizontalPager`; dalla schermata personale è possibile creare un gruppo o unirsi tramite codice.
* Il form consente di creare un soggetto e il relativo voto oppure contribuire a un soggetto esistente. Nel secondo caso nome ed etichette sono in sola lettura.
* Il dettaglio del soggetto presenta medie di gruppo, percentuale bonus e note in ordine cronologico; i voti possono essere aggiornati tramite upsert per dispositivo.
* In assenza di credenziali Supabase, l'app mostra un messaggio di configurazione invece di fallire senza indicazioni.

## Stack Tecnologico

* **Linguaggio:** Kotlin (100% nativo)
* **UI Toolkit:** Jetpack Compose (Material 3)
* **Architettura:** MVVM + Clean Architecture (Repository Pattern) + StateFlow
* **Build System & Test:** Gradle (Kotlin DSL) — testabile su Android Virtual Device (AVD) multipli
* **Backend & Database:** Supabase (PostgreSQL + Realtime + PostgREST)
* **Persistenza Locale:** Jetpack DataStore (Preferences) per nickname locale, `device_id` e lista dei codici gruppo salvati

## Setup del Progetto

1. **Configurazione Supabase:**
   * Crea un progetto su [Supabase](https://supabase.com).
   * Esegui lo script SQL presente in `supabase/schema.sql` (e documentato in `.github/skills/supabase-schema/SKILL.md`) per creare le tabelle `groups`, `subject_instances` e `ratings`.
2. **Variabili d'Ambiente:**
   * Copia `local.properties.example` in `local.properties` (non tracciato da Git) e inserisci le tue chiavi:
     ```properties
     SUPABASE_URL=https://tuo-progetto.supabase.co
     SUPABASE_ANON_KEY=la-tua-chiave-anon-pubblica
     ```
3. **Build & Test su Emulatore:**
   * Apri la cartella in Android Studio o lancia `./gradlew assembleDebug` da terminale.
   * Avvia due istanze di AVD da Android Studio per testare in tempo reale l'aggiunta di voti e note sullo stesso `group_code` da due dispositivi distinti.

Le medie aggregate del gruppo provengono dalla vista `group_leaderboard_view`. Per esporre i dati da Supabase, configura le policy RLS appropriate al modello zero-login e abilita la replica Realtime per `ratings` e `subject_instances` prima di pubblicare l'app.
