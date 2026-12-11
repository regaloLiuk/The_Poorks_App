# UI Spec: Dashboard (Classifica Generale)

Pagina principale di default all'apertura dell'app. Mostra la classifica del gruppo di voto con un'estetica moderna, densa e competitiva (Dark-First Bento UI), senza alcun riferimento sportivo.

## Struttura e Layout
* **Top Bar:**
  * Logo dell'applicazione/gruppo in alto a sinistra.
  * Nome gruppo attivo (es. `"CINEFILI & SERIE TV"`) con selettore rapido se l'utente partecipa a più gruppi, e badge ruolo dell'utente (`[ADMIN]` o `[VALUTATORE]`).
  * Il tasto `+` per proporre un nuovo soggetto è l'azione centrale della Bottom Bar, attiva in modalità proposta **solo per l'Amministratore del gruppo**.
  * Se sono presenti più gruppi, un selettore mostra quelli salvati e consente il passaggio immediato tra le dashboard.
* **Ricerca e Filtro:**
  * Campo di ricerca per nome soggetto e contesto (le categorie sono comuni a tutto il gruppo).
  * Filtri `TUTTI`, `FANTASIA` e `REALI`.
* **Stories Bar (Partecipanti del gruppo):**
  * Primo cerchio: il proprio profilo con etichetta `"Il mio profilo"`.
  * Altri cerchi: i membri attivi del gruppo con avatar, nickname e badge `[ADMIN]` sul creatore del gruppo.
* **Classifica Generale (Lista Card):**
  * Card dei soggetti ordinati per Totale medio decrescente (somma delle categorie + bonus, su `0` – `scala × numero categorie + bonus`); le prime 3 posizioni sono mostrate anche come podio visivo.
  * Ogni riga mostra:
    * **Posizione (`#1`, `#2`, `#3`, ...):** Badge numerico colorato (Oro, Argento, Bronzo per il podio; grigio neutro per le posizioni successive).
    * **Nome e contesto:** nome in grassetto (es. `"Walter White"`) e contesto facoltativo (es. `"Breaking Bad"`).
    * **Tipologia:** Badge `"FANTASIA"` o `"REALE"`.
    * **Score Box (a destra):** Totale medio (es. `10,5 ★` se un bonus è assegnato dalla maggioranza, oppure `8,5`) con il massimo del gruppo.
    * **Sub-statistiche:** media di ogni categoria del gruppo (es. `Recitazione 8,8`), percentuale di ogni bonus (es. `✨ Iconico 80%`) e numero voti.
  * Toccando una card si apre la **pagina di riepilogo** (medie e Social Notes Wall), da cui votare o modificare il proprio voto.
* **Bottom Navigation Bar:**
  * `Dashboard` | `Da Valutare` | `+` (Azione Centrale) | `Gruppo Voto` | `Profilo`.
