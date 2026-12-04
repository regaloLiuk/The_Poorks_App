# UI Spec: Dashboard (Classifica Generale)

Pagina principale di default all'apertura dell'app. Mostra la classifica del gruppo di voto con un'estetica moderna, densa e competitiva (Dark-First Bento UI), senza alcun riferimento sportivo.

## Struttura e Layout
* **Top Bar:**
  * Logo dell'applicazione/gruppo in alto a sinistra.
  * Nome gruppo attivo (es. `"CINEFILI & SERIE TV"`) con selettore rapido se l'utente partecipa a più gruppi, e badge ruolo dell'utente (`[ADMIN]` o `[VALUTATORE]`).
  * Tasto rapido `(+)` per proporre un nuovo soggetto, visibile **solo all'Amministratore del gruppo**.
  * Se sono presenti più gruppi, un selettore mostra quelli salvati e consente il passaggio immediato tra le dashboard.
* **Ricerca e Filtro:**
  * Campo di ricerca per nome soggetto e nomi delle categorie.
  * Filtri `TUTTI`, `FANTASIA` e `REALI`.
* **Stories Bar (Partecipanti del gruppo):**
  * Primo cerchio: il proprio profilo con etichetta `"Il mio profilo"`.
  * Altri cerchi: i membri attivi del gruppo con avatar, nickname e badge `[ADMIN]` sul creatore del gruppo.
* **Classifica Generale (Lista Card):**
  * Card dei soggetti ordinati per punteggio medio decrescente (`0.0` – `11.0`).
  * Ogni riga mostra:
    * **Posizione (`#1`, `#2`, `#3`, ...):** Badge numerico colorato (Oro, Argento, Bronzo per il podio; grigio neutro per le posizioni successive).
    * **Avatar & Nome:** Immagine tonda del soggetto e nome in grassetto (es. `"Walter White"`).
    * **Tipologia:** Badge `"FANTASIA"` o `"REALE"`.
    * **Score Box (a destra):** Punteggio medio complessivo (es. `10.5 ★` con etichetta bonus/lode se prevalente, oppure `8.5`).
    * **Sub-statistiche:** Numero voti (`V: 5`), media Categoria 1 (`C1: 4.8`), media Categoria 2 (`C2: 4.5`) e percentuale bonus (`+B: 80%`).
  * Toccando una card si apre la **Pagina Voto** in modalità dettaglio/contributo per consultare le note e votare o modificare il proprio voto.
* **Bottom Navigation Bar:**
  * `Dashboard` | `Da Valutare` | `+` (Azione Centrale) | `Gruppo Voto` | `Profilo`.
