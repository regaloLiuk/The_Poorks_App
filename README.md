# The Poorks App (Android)

> **Valuta personaggi iconici e persone reali, crea classifiche con i tuoi amici e scopri chi conquista la lode.**

**The Poorks App** (nome in codice *Rankly*, package `com.rankly.app`) è un'applicazione Android nativa che trasforma le discussioni tra amici su serie TV, film, cultura pop e persone reali in classifiche dinamiche e condivise. Niente registrazioni né password: crei un gruppo, condividi il codice invito e inizi subito a votare.

## PWA per iPhone e browser

La versione web installabile è disponibile nella cartella [`pwa/`](pwa/) e viene pubblicata automaticamente su GitHub Pages all'indirizzo:

```text
https://regaloLiuk.github.io/The_Poorks_App/
```

Su iPhone apri l'indirizzo in Safari, premi **Condividi** e scegli **Aggiungi alla schermata Home**. La PWA usa lo stesso progetto Supabase dell'app Android: gruppi, soggetti, votazioni e note sono condivisi. L'identità resta locale al browser, quindi Android e iPhone dello stesso utente vengono trattati come dispositivi diversi.

Per configurare la distribuzione:

1. In **Settings → Pages** scegli **GitHub Actions** come origine.
2. In **Settings → Secrets and variables → Actions → Variables** configura `SUPABASE_URL` e `SUPABASE_ANON_KEY`.
3. Esegui il workflow **Deploy PWA to GitHub Pages** oppure effettua un push su `main`.

---

## Scarica l'APK

[![Android CI and latest APK](https://github.com/regaloLiuk/The_Poorks_App/actions/workflows/android-release.yml/badge.svg)](https://github.com/regaloLiuk/The_Poorks_App/actions/workflows/android-release.yml)

**[Scarica l'ultima versione APK](https://github.com/regaloLiuk/The_Poorks_App/releases/latest/download/app-debug.apk)**

Il link punta sempre alla build più recente pubblicata automaticamente da GitHub Actions dopo ogni aggiornamento di `main`. L'APK è firmato con la chiave di debug Android: sul dispositivo abilita **Installa app sconosciute** per il browser o il gestore download.

---

## Funzionalità Principali

* **Primo Avvio:** profilo locale (nickname + avatar) e scelta tra **creare un gruppo** o **unirsi con codice invito**, anche come votante anonimo.
* **Creazione Gruppo (Amministratore):** nome, logo, **numero e nomi delle categorie (1–5)**, **scala di voto** (da 0 a un massimo tra 1 e 100, passo 0,5 o 1), **bonus (0–3) con nome e valore** e commenti attivabili.
* **Motore di voto:**
  * **Voto** = somma delle categorie.
  * **Bonus** = valori fissi che **non entrano nella media** ma si sommano dopo.
  * **Totale** = Voto + bonus assegnati. Esempio: scala 0–10, Recitazione 8 e Carisma 9, bonus "Iconico" +1 → Voto 8,5 · **Totale 9,5 / 11**.
  * Le classifiche usano la media dei Totali dei membri; voto e bonus restano sempre visibili separatamente.
  * Dopo il primo voto del gruppo **numero di categorie, scala e valori dei bonus si bloccano** (le medie restano coerenti); i nomi restano modificabili.
* **Ruoli nel Gruppo:**
  * **Amministratore:** propone i soggetti, gestisce impostazioni e moderazione (eliminazione soggetti), vota.
  * **Valutatori:** votano i soggetti, lasciano note, vedono le info del gruppo in sola lettura.
* **Partecipanti e Avatar:** barra partecipanti con avatar condivisi (miniature salvate su Supabase), badge `ADMIN`, membri anonimi mostrati come *Utente Anonimo*.
* **Navigazione a 5 Sezioni:**
  1. **Classifica (Dashboard):** podio #1–#3, ricerca, filtri Fantasia/Reali, selettore gruppi, statistiche Bento.
  2. **Da votare:** soggetti non ancora votati, con badge contatore.
  3. **`+` centrale:** l'Amministratore propone un soggetto; il Valutatore apre il primo soggetto da votare.
  4. **Gruppo:** codice invito copiabile/condivisibile, regole di voto, membri, partecipazione anonima, gestione (Admin).
  5. **Profilo:** nickname, avatar, ID dispositivo, statistiche e "I miei voti" (inclusi quelli anonimi).
* **Recupero dispositivo:** codice segreto monouso, mostrato una sola volta e conservato solo come hash su Supabase; dopo il ripristino viene generato un nuovo codice.
* **Pagina Voto & Social Notes Wall:** slider per ogni categoria, bonus, totale live, nota (max 280 caratteri), voto anonimo e bacheca note del gruppo.
* **Aggiornamenti in tempo reale** tramite Supabase Realtime.

---

## Stack Tecnologico

| Livello | Tecnologia |
| :--- | :--- |
| **Linguaggio** | Kotlin (100% nativo) |
| **UI & Design System** | Jetpack Compose + Material 3 — Dark-First Bento UI con la palette del logo (navy, rosa, oro/arancio) |
| **Architettura** | MVVM unidirezionale con un unico `StateFlow<RanklyUiState>` |
| **Persistenza Locale** | Jetpack DataStore (Preferences) |
| **Backend & Database** | Supabase (PostgreSQL, PostgREST, Realtime) |
| **Build & Testing** | Gradle (Kotlin DSL + version catalog), test JUnit sul motore di voto, AVD |

---

## Struttura del Repository

```text
The_Poorks_App/
├── README.md                          # Questo file
├── riepilogo_progetto_rankly.md       # Contesto e decision log del progetto
├── local.properties.example           # Modello per le chiavi Supabase
├── supabase/
│   └── schema.sql                     # Schema v2 idempotente (+ migrazione dalla v1)
├── .github/                           # Istruzioni, agenti, skill e specifiche UI
└── app/src/
    ├── main/java/com/rankly/app/
    │   ├── MainActivity.kt            # Edge-to-edge + tema brand
    │   ├── domain/                    # ScoreEngine, GroupRules, MemberResolver, formattatori
    │   ├── data/local/                # DataStore, ImageCodec (miniature avatar/logo)
    │   ├── data/remote/               # Client Supabase e repository
    │   └── ui/
    │       ├── theme/                 # Colori, tipografia, forme (PoorksTheme)
    │       ├── components/            # Card Bento, badge, avatar, input, stati
    │       ├── dashboard/  pending/  rating/  group/  onboarding/  profile/
    │       ├── MainNavigation.kt      # Route salvabili + Bottom Bar
    │       ├── RanklyRootScreen.kt    # Radice, navigazione ed esiti
    │       └── RanklyViewModel.kt     # Stato unico, caricamento, Realtime, azioni
    └── test/java/com/rankly/app/domain/   # Test JUnit del motore di voto
```

---

## Avvio Rapido (Setup Locale)

1. **Configura Supabase:**
   * Crea un progetto su [Supabase](https://supabase.com).
   * In **Authentication → Providers** abilita **Anonymous Sign-ins**. Rankly usa una sessione anonima verificata da Supabase per identificare il dispositivo senza account o password.
   * Apri l'**SQL Editor** ed esegui `supabase/schema.sql`. Lo script è idempotente: crea le tabelle `groups`, `subject_instances`, `ratings`, `group_members` e quelle interne per il recupero, migra automaticamente un database v1 e abilita Realtime sulle tabelle usate dall'app. Rieseguilo anche dopo aggiornamenti alle policy. Se compare `new row violates row-level security policy for table subject_instances`, controlla che la policy `subjects_insert_admin` sia aggiornata e che l'ID dispositivo del Profilo coincida con `created_by_device_id` del gruppo: la policy richiede entrambe le condizioni.
   * Lo script configura RLS per consentire ai membri di leggere il proprio gruppo, agli amministratori di gestire gruppo e soggetti e a ogni utente anonimo autenticato di modificare solo i propri membri e voti.
   * Prima di reinstallare l'app, apri **Profilo → Recupero dispositivo → Genera o rinnova codice** e salvalo fuori dal telefono. Dopo la reinstallazione, scegli **Ho un codice di recupero** nella schermata iniziale e salva il nuovo codice mostrato. Il codice precedente diventa inutilizzabile; senza un codice salvato non è possibile ricostruire l'identità cancellata dal dispositivo.
2. **Configura le chiavi:**
   * Copia `local.properties.example` in `local.properties` nella root del progetto e inserisci i valori del tuo progetto:
     ```properties
     SUPABASE_URL="https://tuo-progetto.supabase.co"
     SUPABASE_ANON_KEY="la-tua-chiave-anon-pubblica"
     ```
3. **Compila ed esegui:**
   * Usa un JDK 17 o superiore (Android Studio usa il proprio JBR).
   * `./gradlew assembleDebug` per compilare, `./gradlew testDebugUnitTest` per i test del motore di voto.
   * Avvia uno o più **AVD** per provare in parallelo il ruolo di Amministratore e di Valutatore.

## Deploy Automatico su GitHub

Il workflow [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml) esegue test e build su ogni pull request e aggiorna automaticamente la release `latest` ad ogni push su `main`. L'avvio manuale aggiorna la release solo se il workflow viene eseguito sul branch `main`.

1. Nel repository GitHub apri **Settings → Secrets and variables → Actions**.
2. In **Variables** (oppure in **Secrets**) crea:
   * `SUPABASE_URL`: URL pubblico del progetto Supabase.
   * `SUPABASE_ANON_KEY`: chiave anon pubblica del progetto Supabase.
3. Abilita in **Settings → Actions → General → Workflow permissions** l'opzione **Read and write permissions**.
4. Esegui il primo push su `main` oppure avvia manualmente il workflow **Android CI and latest APK**.

La release viene aggiornata senza creare una nuova versione ogni volta: il README usa l'URL stabile `releases/latest/download/app-debug.apk`.
