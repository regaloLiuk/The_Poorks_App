# UI Spec: Gruppo Voto (Gestione e Info Gruppo — Fase 2)

Schermata dedicata alle informazioni del gruppo attivo e alla gestione dei partecipanti, con interfaccia differenziata in base al ruolo dell'utente.

## Comportamento per Ruolo
* **Amministratore Gruppo (`ADMIN`):**
  * Può modificare il nome del gruppo.
  * Può copiare e condividere il `invite_code` (es. `RANK-99B`) o rigenerarlo.
  * Può visualizzare l'elenco dei membri partecipanti e rimuovere eventuali soggetti creati per errore.
  * Può modificare ogni proposta, mentre i membri possono modificare solo le proprie.
* **Valutatore (`EVALUATOR`):**
  * Visualizza in **sola lettura** il nome del gruppo, chi è l'Amministratore, il numero di partecipanti e il `invite_code` (con tasto di copia rapida per invitare altri amici).
  * Può proporre soggetti, votare e commentare.
  * Visualizza tipologia dei soggetti e regole di anonimato, inclusa la scelta se i voti anonimi contribuiscono al risultato.
  * Dispone del pulsante `"Lascia gruppo"` per rimuovere il gruppo dalla propria lista locale.
