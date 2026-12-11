# UI Spec: Da Valutare (Soggetti in Attesa di Voto)

Lista dei soggetti proposti dall'Amministratore del gruppo che l'utente corrente non ha ancora valutato. Funge da bacheca delle attività pendenti per mantenere aggiornata la classifica.

## Struttura e Layout
* **Top Bar:** Titolo `"Da Valutare"` con il contatore dei soggetti in sospeso (es. `"3 soggetti da votare"`).
* **Badge Navigazione:** La bottom bar mostra il numero dei soggetti pendenti sullo stesso ingresso della sezione.
* **Stories Bar:** Barra orizzontale con i membri del gruppo.
* **Lista dei Soggetti Pendenti (Card):**
  * Ogni card mostra:
    * Immagine e Nome del soggetto (es. `"Pedro Pascal"`).
    * Tipologia (`REALE` / `FANTASIA`) e autore della proposta (es. `"Proposto da Admin Marco"`).
    * Anteprima delle categorie e dei bonus del gruppo (es. `Recitazione`, `Carisma`, `✨ Iconico +1`).
    * Pulsante d'azione principale ad alto contrasto: **`VOTA ORA ⭐`** (apre la **Pagina Voto** in modalità `Contribute`).
* **Empty State:** Se l'utente ha già votato tutti i soggetti del gruppo, mostra un'icona celebrativa con il messaggio `"Hai votato tutti i soggetti! Attendi le prossime proposte dell'Amministratore"`.
