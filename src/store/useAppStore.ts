import { create } from 'zustand';

// ─── Tipi ─────────────────────────────────────────────────────────────────────

interface AppState {
  // Anonymous Toggle: se true, i voti vengono inviati con author_id: "Anonymous"
  isAnonymous: boolean;
  toggleAnonymous: () => void;

  // Gruppo attivo (codice inserito nella tab Friends, es: "RANK-99B")
  activeGroupCode: string | null;
  setActiveGroupCode: (code: string | null) => void;

  // Device ID in-memory (letto una sola volta da DeviceIdentityService all'avvio)
  deviceId: string | null;
  setDeviceId: (id: string) => void;
}

// ─── Store ────────────────────────────────────────────────────────────────────

export const useAppStore = create<AppState>((set) => ({
  isAnonymous: false,
  toggleAnonymous: () => set((s) => ({ isAnonymous: !s.isAnonymous })),

  activeGroupCode: null,
  setActiveGroupCode: (code) => set({ activeGroupCode: code }),

  deviceId: null,
  setDeviceId: (id) => set({ deviceId: id }),
}));
