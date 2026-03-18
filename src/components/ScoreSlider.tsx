import { View, Text } from 'react-native';
import Slider from '@react-native-community/slider';
import * as Haptics from 'expo-haptics';

interface Props {
  label: string;
  value: number;
  onChange: (v: number) => void;
}

/**
 * Slider da 0.0 a 5.0 con step 0.5 e feedback tattile ad ogni scatto.
 * Usato per cat1 e cat2 nella schermata di voto.
 */
export function ScoreSlider({ label, value, onChange }: Props) {
  const handleChange = (v: number) => {
    const rounded = Math.round(v * 2) / 2; // step 0.5
    if (rounded !== value) {
      Haptics.selectionAsync();
      onChange(rounded);
    }
  };

  return (
    <View className="mb-4">
      <View className="flex-row justify-between mb-1">
        <Text className="text-sm font-medium text-foreground">{label}</Text>
        <Text className="text-sm font-bold text-primary">{value.toFixed(1)}</Text>
      </View>
      <Slider
        minimumValue={0}
        maximumValue={5}
        step={0.5}
        value={value}
        onValueChange={handleChange}
        minimumTrackTintColor="#6d28d9"
        maximumTrackTintColor="#e5e7eb"
        thumbTintColor="#6d28d9"
      />
      <View className="flex-row justify-between mt-0.5">
        <Text className="text-xs text-muted">0</Text>
        <Text className="text-xs text-muted">5</Text>
      </View>
    </View>
  );
}
