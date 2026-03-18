import * as Application from 'expo-application';
import * as SecureStore from 'expo-secure-store';
import { Platform } from 'react-native';

const DEVICE_ID_KEY = 'secure_device_identity';

/** ID fisso usato in modalità mock — corrisponde ai rating di esempio in mock.ts */
export const MOCK_DEVICE_ID = 'MOCK_DEVICE_ME';

export class DeviceIdentityService {
  static async getDeviceId(): Promise<string> {
    // In modalità mock restituisce sempre l'ID fisso per allinearsi ai dati di esempio
    if (process.env.EXPO_PUBLIC_MOCK === 'true') return MOCK_DEVICE_ID;

    // 1. Controlla se abbiamo già generato e salvato un ID in precedenza
    const existingId = await SecureStore.getItemAsync(DEVICE_ID_KEY);
    if (existingId) return existingId;

    // 2. Generazione hardware-based
    let newId: string | null = null;
    if (Platform.OS === 'android') {
      newId = Application.getAndroidId();
    } else if (Platform.OS === 'ios') {
      newId = await Application.getIosIdForVendorAsync();
    }

    // 3. Fallback (se i permessi falliscono o per Web)
    if (!newId) {
      newId = `usr_${Math.random().toString(36).substring(2, 15)}`;
    }

    // 4. Persistenza sicura
    await SecureStore.setItemAsync(DEVICE_ID_KEY, newId);
    return newId;
  }
}