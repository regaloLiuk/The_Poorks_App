# The Poorks App (Android)

> **Valuta personaggi iconici e persone reali, crea classifiche con i tuoi amici e scopri chi conquista la lode.**

**The Poorks App** (nome in codice *Rankly*, package `com.rankly.app`) è un'applicazione Android nativa che trasforma le discussioni tra amici su serie TV, film, cultura pop e persone reali in classifiche dinamiche e condivise. Bastano un nickname e una password: crei un gruppo, condividi il codice invito e inizi subito a votare, ritrovando tutto su ogni dispositivo.

## PWA per iPhone e browser

La versione web installabile è disponibile nella cartella [`pwa/`](pwa/) e viene pubblicata automaticamente su GitHub Pages all'indirizzo:

```text
https://regaloLiuk.github.io/The_Poorks_App/
```

Su iPhone apri l'indirizzo in Safari, premi **Condividi** e scegli **Aggiungi alla schermata Home**. La PWA usa lo stesso progetto Supabase e lo stesso account dell'app Android: accedendo con nickname e password ritrovi gruppi, voti e ruoli (Amministratore o Valutatore) su qualsiasi dispositivo.

Per configurare la distribuzione:

1. In **Settings → Pages** scegli **GitHub Actions** come origine.
2. In **Settings → Secrets and variables → Actions → Variables** configura `SUPABASE_URL` e `SUPABASE_ANON_KEY`.
3. Esegui il workflow **Deploy PWA to GitHub Pages** oppure effettua un push su `main`.

---

## Scarica l'APK

[![Android CI and latest APK](https://github.com/regaloLiuk/The_Poorks_App/actions/workflows/android-release.yml/badge.svg)](https://github.com/regaloLiuk/The_Poorks_App/actions/workflows/android-release.yml)

**[Scarica l'ultima versione APK](https://github.com/regaloLiuk/The_Poorks_App/releases/latest/download/app-release.apk)**

Il link punta sempre alla build più recente pubblicata automaticamente da GitHub Actions dopo ogni aggiornamento di `main`. L'APK è firmato con la chiave di release del progetto, così i nuovi aggiornamenti si installano sopra l'app esistente senza perdere i dati: sul dispositivo abilita **Installa app sconosciute** per il browser o il gestore download.

---

## Funzionalità Principali

* **Account (app e PWA):** registrazione e accesso con **nickname univoco** (3–30 caratteri tra lettere, numeri, punto, trattino e underscore; maiuscole e minuscole non contano) e **password** (8–64 caratteri, salvata solo come hash bcrypt su Supabase). Lo stesso account funziona su Android, iPhone e browser; il nickname si può cambiare dal Profilo e resta sempre univoco.
* **Primo Accesso:** se l'account non ha ancora gruppi si sceglie tra **creare un gruppo** o **unirsi con codice invito**. L'ingresso non è più anonimo: l'anonimato è scelto nella singola votazione.
* **Creazione Gruppo (Amministratore):** nome, logo, tipologia obbligatoria dei soggetti (`REAL` o `FICTIONAL`), possibilità di accettare votazioni anonime e decisione se queste contribuiscono al risultato; **categorie (1–5)**, **scala di voto** (da 0 a un massimo tra 1 e 100, passo 0,5 o 1), **bonus (0–3)** e commenti attivabili. Tipologia e regole anonimato sono immutabili.
* **Motore di voto:**
  * **Voto** = somma delle categorie.
  * **Bonus** = valori fissi che **non entrano nella media** ma si sommano dopo.
  * **Totale** = Voto + bonus assegnati. Esempio: scala 0–10, Recitazione 8 e Carisma 9, bonus "Iconico" +1 → Voto 8,5 · **Totale 9,5 / 11**.
  * Le classifiche usano la media dei Totali dei membri; voto e bonus restano sempre visibili separatamente.
  * Dopo il primo voto del gruppo **numero di categorie, scala e valori dei bonus si bloccano** (le medie restano coerenti); i nomi restano modificabili.
* **Ruoli nel Gruppo:**
  * **Amministratore:** gestisce impostazioni e moderazione, propone soggetti, vota.
  * **Valutatori:** possono proporre soggetti, votare, lasciare note e vedere le info del gruppo in sola lettura.
  * Ogni proposta può essere modificata dal proponente o dall'Amministratore; avatar e fonte esterna sono facoltativi.
* **Partecipanti e Avatar:** barra partecipanti con avatar condivisi (miniature salvate su Supabase), badge `ADMIN`, membri anonimi mostrati come *Utente Anonimo*.
* **Navigazione a 5 Sezioni:**
  1. **Classifica (Dashboard):** podio #1–#3, ricerca, filtri Fantasia/Reali, selettore gruppi, statistiche Bento.
  2. **Da votare:** soggetti non ancora votati, con badge contatore.
  3. **`+` centrale:** ogni membro propone un soggetto; la tab **Da votare** resta disponibile per votare.
  4. **Gruppo:** codice invito copiabile/condivisibile, regole di voto, membri, regole anonime, gestione (Admin).
  5. **Profilo:** nickname univoco, avatar, ID account, cambio password, uscita dall'account, statistiche e "I miei voti" (inclusi quelli anonimi).
* **Migrazione dalla versione senza account:** chi aggiorna l'app senza perdere la sessione crea l'account e conserva gruppi, voti e ruolo di Amministratore.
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
│   └── schema.sql                     # Schema v3 relazionale basato sull'account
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
    │       ├── auth/  dashboard/  pending/  rating/  group/  onboarding/  profile/
    │       ├── MainNavigation.kt      # Route salvabili + Bottom Bar
    │       ├── RanklyRootScreen.kt    # Radice, navigazione ed esiti
    │       └── RanklyViewModel.kt     # Stato unico, caricamento, Realtime, azioni
    └── test/java/com/rankly/app/domain/   # Test JUnit del motore di voto
```

---

## Avvio Rapido (Setup Locale)

1. **Configura Supabase:**
   * Crea un progetto su [Supabase](https://supabase.com).
   * In **Authentication → Providers** abilita **Anonymous Sign-ins**: ogni app o browser usa una sessione anonima solo come canale tecnico, che il database collega all'account dopo registrazione o accesso con nickname e password (non servono email né conferme).
   * Apri l'**SQL Editor** ed esegui `supabase/schema.sql`. Lo script crea la struttura v3: `groups`, `subject_instances`, `ratings`, `group_members`, `group_member_profiles`, la tabella interna `user_accounts` (password con hash bcrypt tramite `pgcrypto`) e le RPC dell'account. Proprietà e appartenenze usano `owner_user_id`/`user_id`, senza collegamenti al dispositivo. Il database di sviluppo può essere ricreato perché i dati della versione precedente non vengono migrati.
   * Lo script configura RLS per consentire ai membri di leggere il proprio gruppo, agli amministratori di gestire gruppo e soggetti e a ogni account di modificare solo i propri membri e voti. Una sessione che non ha effettuato l'accesso non vede alcun dato; nickname e avatar mostrati nei gruppi sono sempre quelli dell'account.
   * **Aggiornamento dalla versione senza account:** esegui lo script prima di distribuire la nuova app e la nuova PWA. Al primo avvio chi ha ancora la sessione precedente sceglie **Crea account** e conserva gruppi e voti. Le versioni precedenti dell'app smettono di funzionare dopo l'esecuzione dello script.
   * **Password dimenticata:** non essendoci email, la password si reimposta dall'SQL Editor (l'utente potrà poi cambiarla dal Profilo):
     ```sql
     UPDATE public.user_accounts
     SET password_hash = extensions.crypt('NuovaPassword123', extensions.gen_salt('bf', 10))
     WHERE lower(nickname) = lower('nickname-utente');
     ```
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
3. In **Secrets** crea le chiavi di firma Android (per mantenere la stessa firma ad ogni aggiornamento):
   * `ANDROID_KEYSTORE_BASE64`: keystore `.jks` convertito in Base64.
   * `ANDROID_KEYSTORE_PASSWORD`: password del keystore.
   * `ANDROID_KEY_ALIAS`: alias della chiave (es. `poorks`).
   * `ANDROID_KEY_PASSWORD`: password della chiave.
4. Abilita in **Settings → Actions → General → Workflow permissions** l'opzione **Read and write permissions**.
5. Esegui il primo push su `main` oppure avvia manualmente il workflow **Android CI and latest APK**.

La release viene aggiornata senza creare una nuova versione ogni volta: il README usa l'URL stabile `releases/latest/download/app-release.apk`.
