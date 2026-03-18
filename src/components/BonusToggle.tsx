import { Pressable, View, Text } from 'react-native';
import * as Haptics from 'expo-haptics';

interface Props {
  label: string;           // Etichetta del bonus (es: "Carisma", "Stile")
  value: boolean;
  onChange: (v: boolean) => void;
}

/**
 * Toggle pulsante per il bonus specifico del soggetto.
 * L'etichetta è dinamica e proviene da SubjectInstance.bonus_label.
 */
export function BonusToggle({ label, value, onChange }: Props) {
  const handlePress = () => {
    Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Medium);
    onChange(!value);
  };

  return (
    <Pressable
      onPress={handlePress}
      className={`flex-row items-center justify-between rounded-2xl px-4 py-4 mb-4 border-2 active:opacity-80 ${
        value
          ? 'bg-accent/10 border-accent'
          : 'bg-surface border-transparent'
      }`}
    >
      <View>
        <Text className="text-xs text-muted uppercase tracking-widest mb-0.5">Bonus</Text>
        <Text className="text-base font-semibold text-foreground">{label}</Text>
      </View>
      <View
        className={`w-10 h-10 rounded-full items-center justify-center ${
          value ? 'bg-accent' : 'bg-muted/20'
        }`}
      >
        <Text className="text-lg">{value ? '+1' : '0'}</Text>
      </View>
    </Pressable>
  );
}
