import { View, Text, Pressable } from 'react-native';
import * as Haptics from 'expo-haptics';
import { Rating, computeScore } from '../types/schema';

interface Props {
  rating: Rating;
}

export function RatingCard({ rating }: Props) {
  const total = computeScore(rating.scores);

  const handlePress = () => {
    Haptics.selectionAsync();
  };

  return (
    <Pressable
      onPress={handlePress}
      className="bg-surface rounded-2xl px-4 py-4 mb-3 active:opacity-80"
    >
      {/* Row: Punteggio totale */}
      <View className="flex-row items-center justify-between mb-3">
        <Text className="text-base font-semibold text-foreground">
          Voto #{rating._id.slice(-4)}
        </Text>
        <View className="bg-primary px-3 py-1 rounded-full">
          <Text className="text-primary-foreground font-bold text-sm">
            {total.toFixed(1)}/11
          </Text>
        </View>
      </View>

      {/* Scores row */}
      <View className="flex-row gap-3">
        <ScorePill label="Cat 1" value={rating.scores.cat1} />
        <ScorePill label="Cat 2" value={rating.scores.cat2} />
        <View className="flex-row items-center gap-1.5">
          <View
            className={`w-2.5 h-2.5 rounded-full ${
              rating.scores.hasBonus ? 'bg-accent' : 'bg-muted'
            }`}
          />
          <Text className="text-xs text-muted">
            {rating.scores.hasBonus ? 'Bonus +1' : 'No bonus'}
          </Text>
        </View>
      </View>

      {/* Nota */}
      {!!rating.note && (
        <Text className="mt-3 text-sm text-muted italic" numberOfLines={2}>
          &ldquo;{rating.note}&rdquo;
        </Text>
      )}
    </Pressable>
  );
}

function ScorePill({ label, value }: { label: string; value: number }) {
  return (
    <View className="flex-row items-center gap-1">
      <Text className="text-xs text-muted">{label}</Text>
      <Text className="text-xs font-bold text-foreground">{value.toFixed(1)}</Text>
    </View>
  );
}
