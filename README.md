# Rankly (Android)

> **Valuta personaggi iconici e persone reali, crea classifiche con i tuoi amici e scopri chi conquista la Lode (11/11).**

**Rankly** è un'applicazione Android nativa progettata per trasformare le discussioni tra amici su serie TV, film, cultura pop e persone reali in classifiche dinamiche e condivise. Niente registrazioni complesse, niente password: crei un gruppo, condividi il codice invito e inizi subito a votare.

---

## Funzionalità Principali

* **Primo Avvio:** Schermata iniziale dedicata alla scelta tra creazione di un nuovo gruppo o ingresso tramite codice invito.
* **Creazione Gruppo:** Nome, logo caricato dal dispositivo, categorie 1 e 2, etichetta bonus, scala di voto e commenti configurabili dall'Amministratore.
* **Ingresso nel Gruppo:** Supporto a nickname locale o modalità votante anonimo.
* **Avatar:** Foto caricata dal dispositivo dal primo avvio o dalla schermata Profilo.
* **Dashboard Attiva:** Selettore rapido dei gruppi salvati, barra di ricerca soggetti/categorie e filtri per tipologia Reale/Fantasia.
* **Partecipanti Reali:** La barra membri mostra l'Amministratore e i dispositivi effettivamente presenti tramite votazioni, senza dati segnaposto.
* **Gestione Gruppo:** L'Amministratore accede a una schermata dedicata per modificare nome, logo, categorie, bonus, scala e commenti.

* **Ruoli Chiari nel Gruppo:**
  * **Amministratore Gruppo:** Crea il gruppo, gestisce le impostazioni e propone i nuovi soggetti da valutare definendo le categorie di giudizio. Partecipa a sua volta alle votazioni.
  * **Valutatori:** Partecipano al gruppo tramite codice invito, votano i soggetti proposti dall'Amministratore e lasciano note nella bacheca condivisa.
* **Sistema di Valutazione 0–11 (10 con Lode):**
  * **Categoria 1 (`0.0` – `5.0`, step `0.5`):** Prima dimensione di giudizio (es. *Carisma*, *Recitazione*, *Simpatia*).
  * **Categoria 2 (`0.0` – `5.0`, step `0.5`):** Seconda dimensione di giudizio (es. *Scrittura*, *Stile*, *Coerenza*).
  * **Punto Bonus (`0` o `+1`):** Etichetta personalizzabile dal creatore (es. *Iconico*, *Plot Twist*, *Effetto Wow*) che assegna la Lode portando il punteggio massimo a **11.0**.
  * **Coerenza Matematica:** Le etichette delle categorie e del bonus vengono fissate alla creazione del soggetto e bloccate in sola lettura per tutti i valutatori del gruppo.
* **Navigazione a 5 Sezioni:**
  1. **Dashboard:** Classifica generale del gruppo aggiornata in tempo reale con podio visivo, medie per categoria e storie dei membri.
  2. **Da Valutare:** Bacheca delle proposte inserite dall'Amministratore che non hai ancora votato.
  3. **Pagina Voto:** Scheda interattiva con slider a scatti, toggle bonus, punteggio stimato live, opzione **Voto Anonimo** e **Social Notes Wall**.
  4. **Gruppo Voto:** Gestione del gruppo e dei partecipanti (modificabile dall'Amministratore, sola lettura per i Valutatori — *in sviluppo*).
  5. **Profilo:** Personalizzazione del nickname locale e riepilogo attività (*in sviluppo*).
* **Zero-Login & Privacy:** Identificazione istantanea tramite UUID salvato localmente sul dispositivo (`Jetpack DataStore`) + nickname locale, con possibilità di pubblicare voti e commenti in forma anonima.

---

## Stack Tecnologico

| Livello | Tecnologia |
| :--- | :--- |
| **Linguaggio** | Kotlin (100% nativo) |
| **UI & Design System** | Jetpack Compose + Material 3 (Dark-First Bento UI) |
| **Architettura** | MVVM Unidirezionale + Clean Architecture + `StateFlow` |
| **Persistenza Locale** | Jetpack DataStore (Preferences) |
| **Backend & Database** | Supabase (PostgreSQL, PostgREST, Realtime) |
| **Build & Testing** | Gradle (Kotlin DSL) + Android Virtual Device (AVD) |

---

## Struttura del Repository

```text
rankly-android/
├── README.md                          # Panoramica del progetto (questo file)
├── AGENT_SPECS_AND_FLOWS.md           # Specifiche tecniche, ruoli e flussi per agenti AI
├── supabase/
│   └── schema.sql                     # DDL PostgreSQL, indici e viste aggregate
├── .github/
│   ├── copilot-instructions.md        # Direttive globali di sviluppo per AI
│   ├── agents/
│   │   ├── android-architect.agent.md # Agente UI Compose, ViewModel e Navigazione
│   │   └── supabase-backend.agent.md  # Agente DB PostgreSQL, Realtime e Repository
│   ├── skills/
│   │   ├── rating-engine/SKILL.md     # Regole matematiche 0-11 e anonimato
│   │   └── supabase-schema/SKILL.md   # Riferimento schema relazionale
│   └── ui_specs/
│       ├── DASHBOARD.md               # Specifica schermata Classifica Generale
│       ├── DA_VALUTARE.md             # Specifica schermata Soggetti in attesa di voto
│       ├── PAGINA_VOTO.md             # Specifica schermata Valutazione & Note Social
│       ├── GRUPPO_VOTO.md             # Specifica schermata Gestione/Info Gruppo
│       └── PROFILO.md                 # Specifica schermata Profilo Utente
└── app/                               # Codice sorgente Android (Kotlin + Compose)
```

---

## Avvio Rapido (Setup Locale)

1. **Configura Supabase:**
   * Crea un nuovo progetto su [Supabase](https://supabase.com).
   * Apri l'**SQL Editor** ed esegui lo script `supabase/schema.sql` per creare le tabelle `groups`, `subject_instances`, `ratings` e la vista `group_leaderboard_view`.
   * Abilita **Realtime** sulle tabelle `ratings` e `subject_instances`.
2. **Configura le Variabili d'Ambiente:**
   * Copia `local.properties.example` in `local.properties` nella root del progetto:
     ```properties
     SUPABASE_URL="https://tuo-progetto.supabase.co"
     SUPABASE_ANON_KEY="la-tua-chiave-anon-pubblica"
     ```
3. **Compila ed Esegui su Emulatore:**
   * Sincronizza Gradle (`./gradlew assembleDebug`).
   * Avvia uno o più **Android Virtual Device (AVD)** per testare in tempo reale la creazione di soggetti lato *Amministratore* e l'invio dei voti lato *Valutatore*.
