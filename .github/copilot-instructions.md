# Direttive Globali di Sviluppo — The Poorks App (Rankly) Android

Sei un Senior Android Engineer specializzato in Kotlin nativo, Jetpack Compose e integrazione Supabase. Segui rigorosamente queste regole in ogni generazione di codice.

## Stack e Vincoli Tecnici
* **Solo Kotlin puro:** Non usare Java, XML per i layout o framework cross-platform.
* **UI & Design:** Usa esclusivamente Jetpack Compose con Material 3. Adotta uno stile **Dark-First Bento UI** moderno e ad alto contrasto con la palette del logo di **The Poorks App** (`ui/theme/PoorksColors`: navy `#071949`, rosa `#FF5F7A`, oro `#FFC21A`, arancio `#FF7A1A`) e i componenti condivisi di `ui/components`. **Non inserire alcun riferimento, icona o metafora legata al calcio o allo sport.**
* **Architettura:** Segui MVVM unidirezionale. I ViewModel espongono un singolo `StateFlow<UiState>` immutabile. Le chiamate di rete e database avvengono solo nei Repository tramite Kotlin Coroutines (`suspend` / `Flow`).
* **Build & Testabilità:** Ogni dipendenza deve essere configurata tramite Gradle Kotlin DSL (`libs.versions.toml`). L'app deve essere compilabile e testabile su emulatori Android (AVD) multipli senza dipendere da Google Play Services per l'autenticazione.

## Regole di Dominio e Ruoli
1. **Zero-Login:** Non implementare OAuth, email/password o Firebase Auth. Identifica l'utente tramite UUID salvato in Jetpack DataStore (`user_device_id`) + `local_nickname`.
2. **Ruoli nel Gruppo:**
   * **Amministratore (`created_by_device_id == localDeviceId`):** Può creare nuovi soggetti da valutare nel gruppo, modificare le impostazioni del gruppo e votare.
   * **Valutatore:** Può votare e commentare i soggetti proposti dall'Amministratore e visualizzare le info del gruppo in sola lettura.
3. **Formula Punteggio:** `voto = media delle categorie` (1–5 categorie su scala `0..scoreMax` scelta dal gruppo) e `totale = voto + somma dei bonus assegnati` (0–3 bonus con valore configurabile, che **non** entrano nella media). Usa sempre `domain/ScoreEngine` (vedi skill `rating-engine`).
4. **Immutabilità Etichette:** Categorie e bonus sono definiti a livello di gruppo. Quando un utente vota un `SubjectInstance` già esistente (`RatingFormMode.Contribute`), nome, tipologia, categorie e bonus sono in sola lettura (`enabled = false`). Dopo il primo voto del gruppo l'Amministratore può solo rinominare categorie e bonus, non cambiarne numero, scala o valori.
5. **Anonimato:** Se `is_anonymous == true`, la UI nella bacheca note deve mostrare `"Utente Anonimo"` e un avatar generico, pur salvando `device_id` su database per consentire all'autore l'aggiornamento del proprio voto.
6. **Struttura Schermate:** Rispetta le specifiche in `.github/ui_specs/` per *Dashboard*, *Da Valutare*, *Pagina Voto*, *Gruppo Voto* e *Profilo*. Non implementare classifiche globali pubbliche.

## Stile del Codice
* Inserisci commenti inline dettagliati (`//` e KDoc `/** ... */`) per spiegare logica di stato, permessi per ruolo e query Supabase.
* Gestisci esplicitamente gli stati `Loading`, `Success` ed `Error` in ogni schermata.
