# Product Vision & Requisiti

## Identità del Prodotto
Un'app mobile social focalizzata sulla privacy, senza obbligo di login. Gli utenti possono valutare soggetti ("SubjectInstance") all'interno di gruppi chiusi, mantenendo il pieno controllo sul proprio anonimato.

## Funzionalità Core
- **Hardware-based Identity**: Nessun form di registrazione. Identificazione fluida e sicura via device ID.
- **Scoring System**: Basato su due categorie variabili + 1 bonus specifico del soggetto. Punteggio Max: 11.
- **Anonymous Mode**: Possibilità di offuscare la propria identità a livello di singolo voto (author_id = "Anonymous").
- **Haptic UI (Vibe Coding)**: Interfaccia altamente responsiva, minimalista, con feedback tattili (Expo Haptics) ad ogni interazione.

## UI/UX (Tabs)
1. **Home**: Dashboard personale ("I miei voti").
2. **Friends**: Gestione gruppi tramite codici di accesso (es: `RANK-99B`).
3. **Note Wall**: Feed globale anonimizzato dei commenti.