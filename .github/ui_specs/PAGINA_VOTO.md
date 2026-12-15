# UI Spec: Pagina Voto (Valutazione & Social Notes Wall)

Schermata centrale per assegnare i punteggi a un soggetto, consultarne il breakdown e leggere le note del gruppo.

## Permessi per Ruolo
* **Tutti i membri (`RatingFormMode.Create`):** Quando creano un nuovo soggetto, definiscono Nome, contesto facoltativo, avatar e fonte esterna facoltativi; la tipologia è vincolata a quella del gruppo. Assegnano il primo voto. Categorie e bonus sono quelli configurati nel gruppo.
* **Valutatore e Amministratore (`RatingFormMode.Contribute`):** Su un soggetto già esistente, nome, tipologia, categorie e bonus sono bloccati in sola lettura (`enabled = false` con icona lucchetto). L'utente può modificare solo i propri voti e la propria nota.

## Struttura e Layout
* **Header:**
  * Pulsante indietro `←` e titolo `"Nuova Valutazione"` (in creazione) oppure `"Valuta Soggetto"` (in contributo).
  * Badge di stato (`"In attesa di voto"` o `"Già valutato"`).
* **Card Soggetto:**
  * In modalità `Contribute`, nome, tipologia e tutte le etichette sono presentate come informazioni bloccate e non modificabili.
* **Card Soggetto:**
  * Immagine del soggetto e badge tipologia (`FANTASIA` / `REALE`).
  * Nome in evidenza e gruppo di appartenenza.
* **Sezione Punteggi:**
  * **Categorie (1–5, definite dal gruppo):** per ognuna nome + slider interattivo (`0` – `scala del gruppo`, passo `0,5` o `1`) con valore numerico a destra. Il **Voto** è la somma delle categorie.
  * **Bonus (0–3, definiti dal gruppo):** un interruttore per bonus con nome e valore (es. `✨ Iconico (+1)`); i bonus non entrano nella media ma si sommano al Voto.
  * **Totale Calcolato Live:** Pillola in grande evidenza che mostra la somma aggiornata in tempo reale (es. `TOTALE: 9,5 / 11` con `Voto 8,5 / 10` e `Bonus +1`).
* **Note e Privacy:**
  * Campo testo multi-riga per la nota della valutazione (max 280 caratteri).
  * Switch **`Voto Anonimo`** per la singola votazione; il gruppo può impedirlo oppure consentirlo ma escluderlo dal risultato finale.
  * Pulsante primario **`SALVA VALUTAZIONE`**.
* **Social Notes Wall (Sotto il form in modalità `Contribute`):**
  * Elenco delle note pubblicate dagli altri membri del gruppo per quel soggetto, con avatar, nickname (o `"Utente Anonimo"`), punteggio assegnato e testo della nota.
