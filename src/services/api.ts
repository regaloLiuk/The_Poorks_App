import axios from 'axios';
import Constants from 'expo-constants';
import { Platform } from 'react-native';

// Funzione helper per determinare l'URL base corretto
const getBaseUrl = () => {
  // 1. In Produzione (es. Vercel, EAS Build con server Node)
  if (process.env.EXPO_PUBLIC_API_URL) {
    return process.env.EXPO_PUBLIC_API_URL;
  }

  // 2. In Sviluppo (Expo Go / Development Build)
  // Constants.expoConfig.hostUri ci restituisce l'IP e la porta esatti del bundler Metro (es. 192.168.1.10:8081)
  const debuggerHost = Constants.expoConfig?.hostUri;
  
  if (debuggerHost) {
    return `http://${debuggerHost}/api`;
  }

  // 3. Fallback per Web o Simulatori standard
  if (Platform.OS === 'web') {
    return '/api';
  }
  
  return 'http://localhost:8081/api';
};

export const apiClient = axios.create({
  baseURL: getBaseUrl(),
  headers: {
    'Content-Type': 'application/json',
  },
  // Impostiamo un timeout per evitare chiamate appese in caso di problemi di rete
  timeout: 10000, 
});

// ─── Atlas App Services client ────────────────────────────────────────────────
// Questa istanza punta direttamente agli HTTPS Endpoints di MongoDB Atlas.
// L'API key viene letta dalla variabile d'ambiente EXPO_PUBLIC_ATLAS_API_KEY.
export const atlasApi = axios.create({
  baseURL: process.env.EXPO_PUBLIC_ATLAS_BASE_URL ?? '',
  headers: {
    'Content-Type': 'application/json',
    'apiKey': process.env.EXPO_PUBLIC_ATLAS_API_KEY ?? '',
  },
  timeout: 10000,
});

// Interceptor per loggare gli errori in console durante lo sviluppo
const errorInterceptor = (error: unknown) => {
  if (axios.isAxiosError(error)) {
    console.error('API Error:', error.response?.data ?? error.message);
  }
  return Promise.reject(error);
};

apiClient.interceptors.response.use((response) => response, errorInterceptor);
atlasApi.interceptors.response.use((response) => response, errorInterceptor);