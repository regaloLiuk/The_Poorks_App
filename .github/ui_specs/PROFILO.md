# UI Spec: Profilo Utente (Fase 2)

Schermata personale per gestire il proprio account (nickname univoco + password) e consultare il riepilogo delle proprie attività. Lo stesso account è usato dall'app Android e dalla PWA.

## Struttura e Layout
* **Identità dell'account:**
  * Avatar personalizzabile, salvato sull'account e mostrato nei gruppi in cui non si partecipa in forma anonima.
  * Campo editabile per il **nickname**: è univoco in tutta l'app (senza distinzione tra maiuscole e minuscole), viene verificato da Supabase e aggiornato in tutti i gruppi e nelle note non anonime.
  * Visualizzazione informativa del proprio ID account (abbreviato, con opzione di copia per supporto/debug).
* **Riepilogo Attività:**
  * Numero totale di gruppi a cui l'utente partecipa (distinguendo quelli in cui è `ADMIN` da quelli in cui è `EVALUATOR`).
  * Numero totale di valutazioni espresse e media generale dei voti assegnati.
* **Gestione Gruppi Salvati:**
  * Pulsante rapido per **Creare un nuovo gruppo** o **Unirsi a un gruppo esistente tramite Codice Invito**.
* **Account:**
  * **Cambia password:** richiede la password attuale; dopo il cambio gli altri dispositivi devono accedere di nuovo.
  * **Esci dall'account:** con conferma; rimuove i dati dell'account dal dispositivo (gruppi e voti restano salvati su Supabase).
