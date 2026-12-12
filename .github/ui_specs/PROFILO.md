# UI Spec: Profilo Utente (Fase 2)

Schermata personale per gestire la propria identità locale (Zero-Login) e consultare il riepilogo delle proprie attività.

## Struttura e Layout
* **Identità Locale:**
  * Avatar generato o personalizzabile.
  * Campo editabile per modificare il **`local_nickname`** (aggiornato in Jetpack DataStore e riflesso sui futuri voti non anonimi).
  * Visualizzazione informativa del proprio `user_device_id` (abbreviato, con opzione di copia per supporto/debug).
* **Riepilogo Attività:**
  * Numero totale di gruppi a cui l'utente partecipa (distinguendo quelli in cui è `ADMIN` da quelli in cui è `EVALUATOR`).
  * Numero totale di valutazioni espresse e media generale dei voti assegnati.
* **Gestione Gruppi Salvati:**
  * Pulsante rapido per **Creare un nuovo gruppo** o **Unirsi a un gruppo esistente tramite Codice Invito**.
* **Recupero Dispositivo:**
  * Consente di generare o rinnovare un codice segreto monouso, mostrato una sola volta e mai conservato in chiaro.
  * Consente di ripristinare l'identità stabile e i gruppi dopo una reinstallazione; il riscatto invalida il codice usato e ne genera uno nuovo da salvare.
