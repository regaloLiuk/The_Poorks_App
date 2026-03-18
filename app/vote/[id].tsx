/**
 * Schermata di voto — /vote/[id]
 *
 * Carica il SubjectInstance per ID, espone gli slider per cat1 e cat2
 * con le label personalizzate, il BonusToggle con bonus_label,
 * un campo nota e il toggle anonimato. Calcola il punteggio live.
 *
 * Navigazione: SubjectCard → router.push(`/vote/${subject._id}`)
 */
import { useState } from 'react';
import {
  View,
  Text,
  ScrollView,
  TextInput,
  Pressable,
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  Alert,
} from 'react-native';
import { useLocalSearchParams, useRouter } from 'expo-router';
import * as Haptics from 'expo-haptics';

import { useSubject } from '@/src/hooks/useSubjects';
import { useSubmitRating } from '@/src/hooks/useRatings';
import { ScoreSlider } from '@/src/components/ScoreSlider';
import { BonusToggle } from '@/src/components/BonusToggle';
import { useAppStore } from '@/src/store/useAppStore';
import { computeScore } from '@/src/types/schema';

export default function VoteScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const router = useRouter();

  const deviceId = useAppStore((s) => s.deviceId);
  const isAnonymous = useAppStore((s) => s.isAnonymous);
  const toggleAnonymous = useAppStore((s) => s.toggleAnonymous);

  // ─── Fetch soggetto ─────────────────────────────────────────────────────────
  const { data: subject, isLoading, isError } = useSubject(id ?? '');

  // ─── Stato del form ─────────────────────────────────────────────────────────
  const [cat1, setCat1] = useState(2.5);
  const [cat2, setCat2] = useState(2.5);
  const [hasBonus, setHasBonus] = useState(false);
  const [note, setNote] = useState('');

  // ─── Mutazione ──────────────────────────────────────────────────────────────
  const { mutate: submitRating, isPending } = useSubmitRating();

  // ─── Punteggio live ─────────────────────────────────────────────────────────
  const totalScore = computeScore({ cat1, cat2, hasBonus });

  // ─── Submit ─────────────────────────────────────────────────────────────────
  const handleSubmit = () => {
    if (!deviceId || !subject) return;

    Haptics.notificationAsync(Haptics.NotificationFeedbackType.Success);

    submitRating(
      {
        subjectID: subject._id,
        // Privacy: se anonimo invia "Anonymous", altrimenti il vero deviceId
        deviceID: isAnonymous ? 'Anonymous' : deviceId,
        isAnonymous,
        scores: { cat1, cat2, hasBonus },
        note: note.trim(),
      },
      {
        onSuccess: () => {
          Haptics.notificationAsync(Haptics.NotificationFeedbackType.Success);
          router.back();
        },
        onError: (err) => {
          Haptics.notificationAsync(Haptics.NotificationFeedbackType.Error);
          Alert.alert('Errore', err.message ?? 'Impossibile inviare il voto.');
        },
      },
    );
  };

  // ─── Loading / Error ─────────────────────────────────────────────────────────
  if (isLoading) {
    return (
      <View className="flex-1 items-center justify-center bg-background">
        <ActivityIndicator color="#6d28d9" />
      </View>
    );
  }

  if (isError || !subject) {
    return (
      <View className="flex-1 items-center justify-center bg-background px-8">
        <Text className="text-lg font-semibold text-foreground mb-2">
          Soggetto non trovato
        </Text>
        <Pressable onPress={() => router.back()} className="mt-4 active:opacity-70">
          <Text className="text-primary text-base font-medium">← Torna indietro</Text>
        </Pressable>
      </View>
    );
  }

  // ─── UI principale ───────────────────────────────────────────────────────────
  return (
    <KeyboardAvoidingView
      className="flex-1 bg-background"
      behavior={Platform.OS === 'ios' ? 'padding' : undefined}
    >
      <ScrollView
        contentContainerStyle={{ paddingBottom: 48 }}
        keyboardShouldPersistTaps="handled"
      >
        {/* Header — Nome soggetto + punteggio live */}
        <View className="px-5 pt-14 pb-6 border-b border-surface">
          <Pressable onPress={() => router.back()} className="mb-3 active:opacity-70">
            <Text className="text-primary text-sm font-medium">← Indietro</Text>
          </Pressable>

          <Text className="text-3xl font-bold text-foreground">{subject.name}</Text>

          {/* Score badge live */}
          <View className="mt-3 self-start bg-primary px-4 py-1.5 rounded-full">
            <Text className="text-primary-foreground font-bold text-base">
              {totalScore.toFixed(1)} / 11
            </Text>
          </View>
        </View>

        <View className="px-5 pt-6 gap-2">
          {/* ── Cat 1 slider ─────────────────────────────────────────────── */}
          <ScoreSlider
            label={subject.cat1_label}
            value={cat1}
            onChange={setCat1}
          />

          {/* ── Cat 2 slider ─────────────────────────────────────────────── */}
          <ScoreSlider
            label={subject.cat2_label}
            value={cat2}
            onChange={setCat2}
          />

          {/* ── Bonus toggle ─────────────────────────────────────────────── */}
          <BonusToggle
            label={subject.bonus_label}
            value={hasBonus}
            onChange={setHasBonus}
          />

          {/* ── Nota testuale ────────────────────────────────────────────── */}
          <View className="mb-4">
            <Text className="text-sm font-medium text-foreground mb-1.5">
              Nota (opzionale)
            </Text>
            <TextInput
              value={note}
              onChangeText={setNote}
              placeholder="Aggiungi un commento..."
              placeholderTextColor="#9ca3af"
              multiline
              numberOfLines={3}
              maxLength={280}
              className="bg-surface rounded-xl px-4 py-3 text-foreground text-base"
              style={{ minHeight: 80, textAlignVertical: 'top' }}
            />
            <Text className="text-xs text-muted mt-1 text-right">
              {note.length}/280
            </Text>
          </View>

          {/* ── Anonimato toggle ─────────────────────────────────────────── */}
          <Pressable
            onPress={() => {
              Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light);
              toggleAnonymous();
            }}
            className="flex-row items-center justify-between bg-surface rounded-xl px-4 py-3 mb-6"
          >
            <View>
              <Text className="text-base text-foreground font-medium">
                Modalità Anonima
              </Text>
              <Text className="text-xs text-muted mt-0.5">
                {isAnonymous
                  ? 'Il tuo deviceID non sarà registrato'
                  : 'Il tuo deviceID verrà salvato'}
              </Text>
            </View>
            <View
              className={`w-12 h-6 rounded-full justify-center ${
                isAnonymous ? 'bg-primary' : 'bg-muted/40'
              }`}
            >
              <View
                className={`w-5 h-5 rounded-full bg-primary-foreground mx-0.5 ${
                  isAnonymous ? 'self-end' : 'self-start'
                }`}
              />
            </View>
          </Pressable>

          {/* ── CTA Submit ───────────────────────────────────────────────── */}
          <Pressable
            onPress={handleSubmit}
            disabled={isPending}
            className="bg-primary rounded-2xl py-4 items-center active:opacity-80 disabled:opacity-50"
          >
            {isPending ? (
              <ActivityIndicator color="#fff" />
            ) : (
              <Text className="text-primary-foreground font-bold text-base">
                Invia voto — {totalScore.toFixed(1)}/11
              </Text>
            )}
          </Pressable>
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}
