# UI Spec: Pagina Voto (Valutazione & Social Notes Wall)

Schermata centrale per assegnare i punteggi a un soggetto, consultarne il breakdown e leggere le note del gruppo.

## Permessi per Ruolo
* **Amministratore (`RatingFormMode.Create`):** Quando crea un nuovo soggetto, definisce Nome, Tipologia (`REALE` / `FANTASIA`), `cat1_label`, `cat2_label`, `bonus_label` e assegna il primo voto.
* **Valutatore e Amministratore (`RatingFormMode.Contribute`):** Su un soggetto già esistente, Nome ed etichette sono bloccati in sola lettura (`enabled = false` con icona lucchetto). L'utente può modificare solo i propri voti e la propria nota.

## Struttura e Layout
* **Header:**
  * Pulsante indietro `←` e titolo `"Nuova Valutazione"` (in creazione) oppure `"Valuta Soggetto"` (in contributo).
  * Badge di stato (`"In attesa di voto"` o `"Già valutato"`).
* **Card Soggetto:**
  * In modalità `Contribute`, nome, tipologia e tutte le etichette sono presentate come informazioni bloccate e non modificabili.
* **Card Soggetto:**
  * Immagine del soggetto e badge tipologia (`FANTASIA` / `REALE`).
  * Nome in evidenza e gruppo di appartenenza.
* **Sezione Punteggi (`0.0` – `11.0`):**
  * **Categoria 1:** Nome categoria + slider interattivo (`0.0` – `5.0`, step `0.5`) con indicatori visivi (cuori/stelle) e valore numerico a destra.
  * **Categoria 2:** Nome categoria + slider interattivo (`0.0` – `5.0`, step `0.5`) con indicatori visivi e valore numerico a destra.
  * **Punto Bonus (`+1`):** Switch/Toggle con l'etichetta personalizzata (es. `Punto Bonus: "Iconico" (+1)`).
  * **Totale Calcolato Live:** Pillola in grande evidenza che mostra la somma aggiornata in tempo reale (es. `TOTALE: 10.5 / 11.0`).
* **Note e Privacy:**
  * Campo testo multi-riga per la nota della valutazione (max 280 caratteri).
  * Switch **`Voto Anonimo`** (se attivo, il nome dell'autore viene oscurato come `"Utente Anonimo"` nel feed del gruppo).
  * Pulsante primario **`SALVA VALUTAZIONE`**.
* **Social Notes Wall (Sotto il form in modalità `Contribute`):**
  * Elenco delle note pubblicate dagli altri membri del gruppo per quel soggetto, con avatar, nickname (o `"Utente Anonimo"`), punteggio assegnato e testo della nota.
