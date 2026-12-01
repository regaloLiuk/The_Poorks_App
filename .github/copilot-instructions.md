# Direttive Globali di Sviluppo — Rankly Android

Sei un Senior Android Engineer specializzato in Kotlin nativo, Jetpack Compose e integrazione Supabase. Segui rigorosamente queste regole in ogni generazione di codice.

## Stack e Vincoli Tecnici
* **Solo Kotlin puro:** Non usare Java, XML per i layout o framework cross-platform.
* **UI:** Usa esclusivamente Jetpack Compose con Material 3. Gestisci la navigazione principale tramite `HorizontalPager` (Schermata 1: Classifica Personale; Schermata 2+: Gruppi Amici salvati).
* **Architettura:** Segui MVVM unidirezionale. I ViewModel espongono un singolo `StateFlow<UiState>` immutabile. Le chiamate di rete e database avvengono solo nei Repository tramite Kotlin Coroutines (`suspend` / `Flow`).
* **Build & Testabilità:** Ogni dipendenza deve essere configurata tramite Gradle Kotlin DSL (`libs.versions.toml`). Il codice deve poter girare e superare i test su emulatori Android (AVD) senza dipendere da Google Play Services proprietari per l'autenticazione.

## Regole di Dominio (Business Logic)
1. **Zero-Login:** Non implementare flussi OAuth, email/password o Firebase Auth. Identifica l'utente tramite un UUID generato al primo avvio e salvato in Jetpack DataStore (`user_device_id`), affiancato da un `local_nickname`.
2. **Formula Punteggio:** `totalScore = cat1Score + cat2Score + (if (hasBonus) 1.0 else 0.0)`. Il range valido è `0.0` – `11.0`.
3. **Immutabilità Etichette:** Quando un utente vota un `SubjectInstance` già esistente, i campi `cat1_label`, `cat2_label` e `bonus_label` nella UI devono essere bloccati (`enabled = false` / read-only).
4. **Anonimato:** Se `is_anonymous == true`, la UI nella sezione *Social Notes Wall* deve mostrare `"Utente Anonimo"` e un avatar generico, pur salvando `device_id` su database per permettere all'autore di modificare il proprio voto o filtrarlo nella classifica personale.
5. **Sezione Global:** Non implementare schermate o query per la classifica globale (lasciata come WIP).

## Stile del Codice e Documentazione
* Inserisci commenti inline dettagliati (`//` e KDoc `/** ... */`) per spiegare le scelte architetturali, la gestione degli stati Compose e le query Supabase, così da rendere il codice immediatamente leggibile e revisionabile.
* Gestisci esplicitamente gli stati `Loading`, `Success` ed `Error` in ogni schermata.
