> Stato implementazione: onboarding creazione/ingresso, dashboard con ricerca e filtri, selettore gruppi, badge pendenti, dettaglio/valutazione aggiornati. Il gruppo contiene ora numero e nomi delle categorie (1–5), scala configurabile, bonus multipli fuori media (nome e valore), logo condiviso e commenti; l'avatar può essere caricato dal dispositivo ed è visibile agli altri membri. Restyling "The Poorks App" con la palette del logo.

## Aggiornamento Dashboard
- Rimosse la scritta applicativa RANKLY e il pulsante rapido duplicato `+` dall'intestazione del gruppo.
- La barra partecipanti usa ora i membri effettivi rilevati dal creatore del gruppo e dai dispositivi che hanno votato i suoi soggetti.
- Gli utenti anonimi sono rappresentati come "Utente Anonimo".
- Gli spazi tra barra ricerca, filtri e prima card della classifica sono stati compattati.

## Gestione Gruppo
- Il pulsante “Gestisci gruppo” apre una schermata dedicata, non il dialog di creazione o unione.
- L'Amministratore può modificare nome, logo, categorie, bonus, scala massima e commenti.
- Le modifiche vengono salvate tramite Supabase e propagate ai soggetti del gruppo.

## Primo avvio
    al primo avvio dell'applicazione l'untente si troverà davanti alla pagina di registrazione in cui avrà la possibilità di:
        - creare un nuovo gruppo di votazioni
        - aggiungersi ad un gruppo già esistente.
## Creazione del gruppo Voto
    se l'utente sceglie di creare un nuovo gruppo di votazioni si aprirà una nuova pagina nella quale dovrà scegliere le varie caratteristiche del gruppo voto:
        - un nome per il gruppo,
        - icona o logo del gruppo,
        - il nome ed il numero di categorie da votare,
        - la scala di votazioni,
        - eventuali bonus e commenti, 
        - ... 
    questi campi saranno poi modificabili solamente dall'amministratore del gruppo nella pagina apposta per la gesione dei gruppi.
## Unione a gruppo voto
    se l'utente sceglie di unirsi ad un gruppo già esistente tramite codice invito, entra con l'account corrente; l'anonimato si sceglie solo nella singola votazione.
    inoltre può avere la possibilità di aggiungere un suo avatar o un icona che lo rappresenterà all'interno della dashboard
## Dashboard
    dopo che l'untete ha creato o si è aggiunto ad un greuppo di votazioni si aprirà la dashboard del gruppo votazioni con la seguente struttura:

        +-----------------------------------------------+
        |   RIEPILOGO INFO GRUPPO VOTO           (LOGO) |
        |                                               |
        +-----------------------------------------------+
        |  nomi dei partecipati al gruppo con icona     |
        |   (P)      (N)      (...)      (...)          |
        +-----------------------------------------------+
        |   🔍 Cerca soggetto o filtra per tipo...      |
        |  [ Tutti ]  [ 🎬 Fantasia ]  [ 👤 Reali ]    |
        +-----------------------------------------------+
        |                                               |
        |  🥇 #1  Walter White             [ 11.0 ★ ]  |
        |         🎬 Fantasia • Breaking Bad           |
        |         Recitazione: 5.0  |  Carisma: 5.0     |
        |         ✨ Bonus: "Iconico" (+1)             |
        |                                               |
        |                                               |
        |  🥈 #2  Keanu Reeves             [  9.5   ]  |
        |         👤 Reale                             |
        |         Simpatia: 5.0     |  Stile: 4.5       |
        |                                               |
        |                                               |
        |  🥉 #3  Severus Piton             [  9.0 ★ ] |
        |         🎬 Fantasia • Harry Potter            |
        |         Scrittura: 4.0    |  Profondità: 4.0  |
        |         ✨ Bonus: "Plot Twist" (+1)           |
        |                                               |
        |                                               |
        |                   ......                      |
        +-----------------------------------------------+
        | VARIE SEZIONI DELL'APPLICAZIONE  (IMG PROFILO)|
        +-----------------------------------------------+

## Pagina di Riepilogo & Social Notes Wall
    questa pagina è raggiungibile cliccando su uno dei soggetti votati e mostra i dettagli delle valutazioni fatte dagli utenti

        +-----------------------------------------------+
        |  ←  Dettaglio Valutazione            [Modifica]|
        +-----------------------------------------------+
        |  🎬 FANTASIA                                  |
        |  Walter White                       [ 10.4 ★ ]|
        |                                     su 11 max |
        |  -------------------------------------------  |
        |  Recitazione   [██████████] 4.9 / 5.0         |
        |  Carisma       [█████████░] 4.5 / 5.0         |
        |  ✨ Bonus "Iconico": assegnato dall'80%       |
        +-----------------------------------------------+
        |  💬 NOTE DEL GRUPPO (4)                       |
        +-----------------------------------------------+
        |  👤 Marco                           [ 11.0 ★ ]|
        |  "Semplicemente il miglior arco narrativo     |
        |   mai scritto per una serie TV."              |
        |  2 ore fa                                     |
        +-----------------------------------------------+
        |  🕵️ Utente Anonimo                  [  9.5   ]|
        |  "Ottimo personaggio ma alla lunga diventa    |
        |   insopportabile."                            |
        |  Ieri                                         |
        +-----------------------------------------------+

## Form di Valutazione
    pagina di valutazione dei soggetti, vi si accede mediante la selezione di uno dei soggetti non ancora valutati dall'apposita sezione,
    oppure cliccando il tasto modifica all'interno di una valutazione già fatta.

        +-----------------------------------------------+
        |  ✕   Nuova Valutazione              [ SALVA ] |
        +-----------------------------------------------+
        |  [ 🎬 Fantasia ]      [ 👤 Persona Reale ]    |
        |                                               |
        |  Nome Soggetto                                |
        |  [ Walter White____________________________ ] |
        |                                               |
        |  CATEGORIA 1                 Punteggio: 4.5   |
        |  [ Recitazione_____________________________ ] |
        |  ●━━━━━━━━━━━━━━━━━━━━━○━━━● (0.0 -> 5.0)     |
        |                                               |
        |  CATEGORIA 2                 Punteggio: 5.0   |
        |  [ Carisma_________________________________ ] |
        |  ●━━━━━━━━━━━━━━━━━━━━━━━━━● (0.0 -> 5.0)     |
        |                                               |
        |  +-----------------------------------------+  |
        |  | ✨ PUNTO BONUS (+1 Lode)         [ ON ] |  |
        |  | Etichetta: [ Iconico_________________ ] |  |
        |  +-----------------------------------------+  |
        |                                               |
        |  TOTALE CALCOLATO:  [ 10.5 / 11 ]             |
        |                                               |
        |  Note (opzionale - max 280 car.)              |
        |  [ Scrivi il perché del tuo voto...       ]   |
        |                                               |
        +-----------------------------------------------+