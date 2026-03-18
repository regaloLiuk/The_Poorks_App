import { SubjectCard } from '@/src/components/SubjectCard';
import { useSubjects } from '@/src/hooks/useSubjects';
import { useAppStore } from '@/src/store/useAppStore';
import * as Haptics from 'expo-haptics';
import { useState } from 'react';
import {
    ActivityIndicator,
    FlatList,
    KeyboardAvoidingView,
    Platform,
    Pressable,
    Text,
    TextInput,
    View,
} from 'react-native';

export default function FriendsScreen() {
  const [inputCode, setInputCode] = useState('');
  const activeGroupCode = useAppStore((s) => s.activeGroupCode);
  const setActiveGroupCode = useAppStore((s) => s.setActiveGroupCode);

  const { data: subjects, isLoading } = useSubjects(activeGroupCode ?? '');

  const handleJoin = () => {
    const code = inputCode.trim().toUpperCase();
    if (!code) return;
    Haptics.notificationAsync(Haptics.NotificationFeedbackType.Success);
    setActiveGroupCode(code);
    setInputCode('');
  };

  const handleLeave = () => {
    Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Medium);
    setActiveGroupCode(null);
  };

  return (
    <KeyboardAvoidingView
      className="flex-1 bg-background"
      behavior={Platform.OS === 'ios' ? 'padding' : undefined}
    >
      {/* Header */}
      <View className="px-5 pt-14 pb-4">
        <Text className="text-3xl font-bold text-foreground">Gruppi</Text>
        <Text className="text-sm text-muted mt-1">
          Accedi con un codice (es: RANK-99B)
        </Text>
      </View>

      {/* Codice di accesso */}
      {!activeGroupCode ? (
        <View className="mx-5 mt-4 gap-3">
          <TextInput
            value={inputCode}
            onChangeText={(t) => setInputCode(t.toUpperCase())}
            placeholder="Inserisci codice gruppo"
            placeholderTextColor="#9ca3af"
            autoCapitalize="characters"
            className="bg-surface rounded-xl px-4 py-3 text-foreground text-base font-mono tracking-widest"
          />
          <Pressable
            onPress={handleJoin}
            className="bg-primary rounded-xl py-3 items-center active:opacity-80"
          >
            <Text className="text-primary-foreground font-semibold text-base">
              Entra nel gruppo
            </Text>
          </Pressable>
        </View>
      ) : (
        <View className="mx-5 mt-4">
          <View className="bg-surface rounded-xl px-4 py-3 flex-row items-center justify-between">
            <View>
              <Text className="text-xs text-muted uppercase tracking-widest">Gruppo attivo</Text>
              <Text className="text-xl font-bold text-primary font-mono mt-0.5">
                {activeGroupCode}
              </Text>
            </View>
            <Pressable onPress={handleLeave} className="active:opacity-60">
              <Text className="text-accent text-sm font-medium">Esci</Text>
            </Pressable>
          </View>
        </View>
      )}

      {/* Lista soggetti */}
      {activeGroupCode && (
        <View className="flex-1 mt-5">
          <Text className="px-5 text-lg font-semibold text-foreground mb-3">
            Soggetti da valutare
          </Text>
          {isLoading ? (
            <ActivityIndicator color="#6d28d9" />
          ) : (
            <FlatList
              data={subjects}
              keyExtractor={(item) => item._id}
              contentContainerStyle={{ paddingHorizontal: 20, paddingBottom: 40 }}
              renderItem={({ item }) => <SubjectCard subject={item} />}
              ListEmptyComponent={
                <Text className="text-center text-muted mt-6">
                  Nessun soggetto in questo gruppo.
                </Text>
              }
            />
          )}
        </View>
      )}
    </KeyboardAvoidingView>
  );
}
