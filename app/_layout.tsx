import FontAwesome from '@expo/vector-icons/FontAwesome';
import { DarkTheme, DefaultTheme, ThemeProvider } from '@react-navigation/native';
import { useFonts } from 'expo-font';
import { Stack } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { useEffect } from 'react';
import 'react-native-reanimated';
import '../global.css';

import { useColorScheme } from '@/components/useColorScheme';
import { QueryProvider } from '@/src/app/providers/QueryProvider';
import { DeviceIdentityService } from '@/src/services/device/DeviceIdentityService';
import { useAppStore } from '@/src/store/useAppStore';

export {
  ErrorBoundary,
} from 'expo-router';

export const unstable_settings = {
  initialRouteName: '(tabs)',
};

SplashScreen.preventAutoHideAsync();

export default function RootLayout() {
  const [loaded, error] = useFonts({
    SpaceMono: require('../assets/fonts/SpaceMono-Regular.ttf'),
    ...FontAwesome.font,
  });
  const setDeviceId = useAppStore((s) => s.setDeviceId);

  useEffect(() => {
    if (error) throw error;
  }, [error]);

  useEffect(() => {
    if (loaded) SplashScreen.hideAsync();
  }, [loaded]);

  // Inizializzazione hardware identity all'avvio — nessun login richiesto
  useEffect(() => {
    DeviceIdentityService.getDeviceId().then(setDeviceId);
  }, [setDeviceId]);

  if (!loaded) return null;

  return (
    <QueryProvider>
      <RootLayoutNav />
    </QueryProvider>
  );
}

function RootLayoutNav() {
  const colorScheme = useColorScheme();

  return (
    <ThemeProvider value={colorScheme === 'dark' ? DarkTheme : DefaultTheme}>
      <Stack>
        <Stack.Screen name="(tabs)" options={{ headerShown: false }} />
        <Stack.Screen name="modal" options={{ presentation: 'modal' }} />
        {/* Schermata di voto — navigazione da SubjectCard */}
        <Stack.Screen
          name="vote/[id]"
          options={{ headerShown: false, animation: 'slide_from_bottom' }}
        />
      </Stack>
    </ThemeProvider>
  );
}
