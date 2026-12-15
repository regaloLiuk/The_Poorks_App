applica le seguenti modifiche all'applicazione ed alla pwa, aggiorna inoltre tutti markdown di conseguenza con le nuove funzionalità e specifiche introdotte

## unione e creazione del gruppo votazioni
1.  Crea un layout dedicato alla selta per la creazione del nuovo gruppo votazioni oppure per unirsi ad ug gruppo già esistente, aprendo poi la pagina corrispondente in base alla scelta effettuata.
2.  Rimuovi la sezione dedicata alla gestione dei dati del profilo personale, lasciando la pagina della creazione del gruppo votazioni focalizzata esclusivamente su tale funzione.
3.  Creazione nuovo gruppo votazioni:   
    - aggiungere un campo per specificare se i soggetti da votare sono personaggi reali o di fantasia, che da quel momento determinerà che tutti i soggetti proposti dovranno rispettare la tipologia scelta (reale o di fantasia).
    - aggiungere la possibilità di accettare votazioni anonime all'interno del gruppo, in modo da permettere a tutti i membri del gruppo di esprimere votazioni anonime. 
    La decisione se le votazioni anonime contano ai fini del risultato finale sara deciso in fase di creazione del gruppo e non modificabile successivamente.
4.  Unione a un gruppo votazioni esistente:
    - rimuovi la possibilità di entrare come votante anonimo, lasciando che tale opzione sia gestita all'interno della singola votazione.

## proposte di valutazione (da valutare assieme fattibilità):
1.  Modificare il il vincolo che permette solamente agli admin di proporre una nuova votazione, consentendo anche ai membri del gruppo di proporre soggetti da votare, uniformando il comportamento dell'applicazine per tutti gli utenti.
    Le votazioni proposte dagli utenti devono rispettare le stesse regole e vincoli delle votazioni create dagli admin, garantendo coerenza e uniformità all'interno del gruppo. 
    La modifica dei dati del soggetto proposto deve essere possibile solamente dall'utente che ha effettuato la proposta e all'amministratore del gruppo, garantendo così il controllo e la coerenza delle informazioni all'interno del gruppo.
2.  Aggiungere nuovi campi facoltativi alla proposta dei soggetti:
    - avatar, in modo da rendere più immediata e riconoscibile l'identità dei soggetti all'interno delle votazioni
    - collegamento a fonti esterne o profili social o altre risorse pertinenti, per fornire ulteriori informazioni sui soggetti proposti

## Voto anonimo
Come specificato nelle sezioni precedenti il funzionamento del voto anonimo cambia. 
In questa nuova versione il voto anonimo deve essere possibile all'interno di ciascuna singola votazione, di fatto non c'è più la possibilità di entrare in un gruppo votazioni come votante anonimo, bensì la scelta di votare in modo anonimo viene effettuata all'interno della singola votazione.
Le valutazioni anonime saranno quindi gestite a livello di singola votazione, e la loro influenza sul risultato finale sarà determinata dalle impostazioni del gruppo decise in fase di creazione.

## modifiche alla struttura del DB
modifica la struttura del DB in modo tale da collegare l'appertenza ad un gruppo di votazioni o la paternità del gruppo al relativo utente, garantendo così la tracciabilità e la gestione corretta dei permessi all'interno dell'applicazione. rimuovendo di fatto i collegamenti al device utilizzato (come da vecchia versione).
Non preoccuparti dei dati già presenti nel DB, in quanto ancora in fase di test e sviluppo, di conseguneza la loro eventuale perdita o modifica non rappresenta un problema. preccupati di creare una nuova struttura solida e coerente con le nuove regole di gestione dei gruppi e delle votazioni e la sua integrità sia da applicazione che da pwa