# Specifiche di Architettura, Ruoli e Flussi Utente — The Poorks App (Rankly)

Questo documento rappresenta la fonte di verità per tutti gli agenti AI e gli sviluppatori che lavorano su **The Poorks App** (nome in codice *Rankly*). Definisce il modello dei ruoli, le 5 schermate dell'applicazione, le regole di business e i percorsi di navigazione dell'utente.

---

## 1. Modello Utenti e Permessi (Zero-Login)

L'applicazione non prevede registrazione tramite email o password. Ogni installazione genera al primo avvio un `user_device_id` (UUID salvato in Jetpack DataStore) abbinato a un `local_nickname`.

### Ruoli nel Gruppo
Il ruolo non è globale sull'app, ma **relativo al singolo gruppo**:

1. **Amministratore Gruppo (`ADMIN`):**
   * È l'utente che ha creato il gruppo (`groups.created_by_device_id == localDeviceId`).
   * **Permessi esclusivi:**
     * Creare e proporre nuovi soggetti (`SubjectInstance`) all'interno del gruppo, definendo Nome, contesto facoltativo e Tipologia (`REAL` / `FICTIONAL`). Categorie e bonus sono quelli configurati per il gruppo.
     * Modificare nome, logo, categorie, scala, bonus e commenti del gruppo nella schermata *Gestisci gruppo* (dopo il primo voto solo i nomi di categorie e bonus).
     * Eliminare soggetti o moderare contenuti del gruppo.
   * **Permessi condivisi:** Può votare tutti i soggetti proposti e pubblicare note (anche anonime).

2. **Valutatore (`EVALUATOR`):**
   * È qualsiasi utente che si unisce a un gruppo esistente inserendo il relativo `invite_code` (es. `RANK-99B`).
   * **Permessi:**
     * Visualizzare la classifica generale nella *Dashboard* e lo storico note.
     * Votare i soggetti proposti dall'Amministratore accedendo da *Da Valutare* o dalla *Dashboard*.
     * Modificare il proprio voto e la propria nota su un soggetto già votato (`UPSERT` su `(subject_instance_id, device_id)`).
     * Visualizzare le informazioni del gruppo in *Gruppo Voto* in **sola lettura**.
   * **Restrizioni:** Non può creare nuovi soggetti nel gruppo né alterare le etichette delle categorie/bonus impostate dall'Amministratore.

---

## 2. Mappa delle 5 Schermate dell'Applicazione

| # | Schermata | Stato | Accesso | Scopo Principale |
| :--- | :--- | :--- | :--- | :--- |
| **1** | **Dashboard** | Core (MVP) | Default all'apertura / Bottom Bar | Classifica generale del gruppo, podio top 3, storie dei membri, accesso rapido ai dettagli. |
| **2** | **Da Valutare** | Core (MVP) | Bottom Bar (Tab 2) | Elenco dei soggetti proposti dall'Amministratore che l'utente non ha ancora votato. |
| **3** | **Pagina Voto** | Core (MVP) | Da *Da Valutare*, *Dashboard* o FAB `+` (solo Admin) | Form di valutazione `0–11`, slider categorie, bonus, anonimato e Social Notes Wall. |
| **4** | **Gruppo Voto** | Fase 2 (WIP) | Bottom Bar (Tab 4) | Impostazioni gruppo e gestione membri (Admin: editabile; Valutatore: sola lettura). |
| **5** | **Profilo** | Fase 2 (WIP) | Bottom Bar (Tab 5) / Top Bar Avatar | Modifica nickname locale, gestione gruppi salvati e statistiche personali. |

---

## 3. Flussi di Navigazione dell'Utente (User Journeys)

### Flusso A: Primo Avvio e Ingresso in un Gruppo
1. L'app si apre e verifica la presenza di `user_device_id` in Jetpack DataStore (lo genera se assente).
2. Se l'utente non appartiene ad alcun gruppo, viene mostrata una pagina iniziale dedicata per inserire il **Nickname Locale** e scegliere se **Creare un nuovo gruppo** (diventando `ADMIN`) oppure **Unirsi con Codice Invito** (diventando `EVALUATOR`).
3. La creazione consente di impostare nome, logo, numero e nomi delle categorie (1–5), scala di voto (0..max, passo 0,5 o 1), bonus (0–3 con nome e valore) e commenti.
4. Una volta configurato il gruppo, l'utente atterra direttamente sulla **Dashboard**.

### Flusso B: Navigazione Principale (Bottom Navigation Bar)
La Bottom Bar mantiene sempre accessibili le destinazioni principali:
* **Tab 1 — Dashboard:** Mostra la classifica aggiornata del gruppo selezionato. In alto è presente la *Stories Bar* con gli avatar dei partecipanti (con badge `[ADMIN]` sul creatore del gruppo) e un selettore/switcher rapido se l'utente partecipa a più gruppi.
* **Tab 2 — Da Valutare:** Mostra un badge numerico con il conteggio dei soggetti ancora senza voto dell'utente. Toccando **`VOTA ORA ⭐`** su una card si apre la **Pagina Voto** in modalità `Contribute`.
* **Azione Centrale (`+`):**
  * Se l'utente è **Amministratore** del gruppo corrente, il pulsante `+` apre la **Pagina Voto** in modalità `Create` per proporre un nuovo soggetto al gruppo.
  * Se l'utente è **Valutatore**, il pulsante `+` reindirizza rapidamente al primo soggetto in sospeso nella lista *Da Valutare* (oppure consente di creare una valutazione privata nella propria lista personale).
* **Tab 4 — Gruppo Voto:** Apre la vista dettagliata del gruppo (codice invito copiabile, elenco membri, permessi differenziati per ruolo).
* **Tab 5 — Profilo:** Apre la schermata personale per aggiornare il `local_nickname` e consultare il proprio `device_id`.

### Flusso C: Valutazione e Consultazione Note (`Pagina Voto`)
1. **Modalità `Create` (Solo Admin):** L'Amministratore inserisce Nome, contesto facoltativo e Tipologia (`REALE` / `FANTASIA`) e assegna il proprio voto iniziale sulle categorie del gruppo. Al salvataggio, il soggetto diventa visibile in tempo reale a tutti i membri del gruppo nella sezione *Da Valutare*.
2. **Modalità `Contribute` (Admin e Valutatori):** L'utente apre un soggetto esistente. Nome, tipologia, categorie e bonus sono bloccati (`read-only` con icona lucchetto). L'utente imposta uno slider per ogni categoria (`0..scoreMax` con il passo del gruppo), attiva/disattiva i bonus, scrive una nota opzionale (max 280 caratteri), sceglie se attivare `Voto Anonimo` e salva. Il totale live è `somma delle categorie + bonus assegnati`.
3. **Aggiornamento Live:** Il salvataggio esegue un `UPSERT` su Supabase; tramite Realtime, la media nella **Dashboard** e il **Social Notes Wall** si aggiornano istantaneamente per tutti i dispositivi connessi.

---

## 4. Vincoli di Design e Direttive UI
* **Identità Visiva:** Tema scuro moderno (*Dark-First Bento UI*) con la palette del logo di **The Poorks App**: fondo navy `#071949`, accento primario rosa `#FF5F7A`, raggi oro `#FFC21A` / arancio `#FF7A1A`, card arrotondate (18–24 dp) e badge oro/argento/bronzo per le prime 3 posizioni.
* **Zero Riferimenti Sportivi:** Nessuna icona, metafora o terminologia legata al calcio o allo sport (usare stelle `⭐`, cuori, badge podio, icone cinema/persone).
* **Classifica Globale:** Esclusa dal perimetro attuale (mantenuta come sviluppo futuro per evitare complessità di moderazione sugli store).
