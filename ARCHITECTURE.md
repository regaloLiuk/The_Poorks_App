# Architettura Tecnica e Stack (2026)

## Mobile Framework
- **Expo SDK 55**: Utilizzato con **New Architecture (JSI/Fabric)** attiva di default per massime prestazioni senza bridge asincrono.
- **Expo Router v4**: Gestione del routing tramite file-system. Utilizziamo i Native Tabs per fluidità nativa.
- **NativeWind v5**: Motore di styling basato su Tailwind CSS v4, compilato nativamente (CSS-first).

## State Management & Dati
- **Server State**: `@tanstack/react-query`. Responsabile del caching, retry, deduplicazione e sincronizzazione con Atlas.
- **Client State**: `zustand`. Gestione di UI state leggeri (es. l'interruttore "Anonymous Toggle").
- **Backend**: MongoDB Atlas App Services (HTTPS Endpoints). Architettura 100% Serverless. Nessun backend Node.js intermedio. Le chiamate provengono direttamente dal client.

## Schemi Dati Principali (MongoDB Atlas)
- **SubjectInstance**: Definisce il soggetto da valutare e personalizza le etichette dell'interfaccia di voto (`cat1_label`, `cat2_label`, `bonus_label`).
- **Rating**: Registra il voto associato a un Subject. Contiene le flag `isAnonymous` e il tracciamento sicuro del `deviceID` (se non anonimizzato volontariamente nel feed).