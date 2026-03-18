import { View, Text, Pressable } from 'react-native';
import * as Haptics from 'expo-haptics';
import { useRouter } from 'expo-router';
import { SubjectInstance } from '../types/schema';

interface Props {
  subject: SubjectInstance;
}

/**
 * Card del soggetto nella tab Gruppi.
 * Mostra le etichette personalizzate e naviga alla schermata di voto.
 */
export function SubjectCard({ subject }: Props) {
  const router = useRouter();

  const handlePress = () => {
    Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light);
    // Navigazione verso la schermata di voto (futura implementazione)
    router.push(`/vote/${subject._id}` as never);
  };

  return (
    <Pressable
      onPress={handlePress}
      className="bg-surface rounded-2xl px-4 py-4 mb-3 active:opacity-75"
    >
      <Text className="text-lg font-bold text-foreground mb-2">{subject.name}</Text>

      <View className="flex-row gap-3 flex-wrap">
        <LabelChip text={subject.cat1_label} />
        <LabelChip text={subject.cat2_label} />
        <LabelChip text={subject.bonus_label} accent />
      </View>
    </Pressable>
  );
}

function LabelChip({ text, accent = false }: { text: string; accent?: boolean }) {
  return (
    <View
      className={`px-3 py-1 rounded-full ${
        accent ? 'bg-accent/15' : 'bg-primary/10'
      }`}
    >
      <Text
        className={`text-xs font-medium ${
          accent ? 'text-accent' : 'text-primary'
        }`}
      >
        {text}
      </Text>
    </View>
  );
}
