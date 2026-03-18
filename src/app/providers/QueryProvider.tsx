/**
 * QueryProvider — TanStack Query client singleton
 *
 * Estratto da _layout.tsx per separare le responsabilità.
 * Importalo come wrapper di alto livello nel RootLayout.
 */
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { PropsWithChildren } from 'react';

// Singleton: un solo QueryClient per tutta la vita dell'app
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      /**
       * 2 retry su network error, poi mostra l'errore.
       * Su mobile le connessioni intermittenti sono normali.
       */
      retry: 2,
      /**
       * 1 minuto: i dati rimangono "fresh" e non triggherano un re-fetch automatico.
       */
      staleTime: 60_000,
      /**
       * 5 minuti: i dati rimangono in memoria (garbage collection) dopo essere inutilizzati.
       */
      gcTime: 5 * 60_000,
    },
    mutations: {
      // Non ritentare le mutation automaticamente (evita doppi submit)
      retry: false,
    },
  },
});

export function QueryProvider({ children }: PropsWithChildren) {
  return (
    <QueryClientProvider client={queryClient}>
      {children}
    </QueryClientProvider>
  );
}
