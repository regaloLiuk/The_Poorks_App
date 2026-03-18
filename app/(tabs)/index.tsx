import { View, Text, FlatList, ActivityIndicator, Pressable } from 'react-native';
import * as Haptics from 'expo-haptics';
import { useAppStore } from '@/src/store/useAppStore';
import { useRatings } from '@/src/hooks/useRatings';
import { RatingCard } from '@/src/components/RatingCard';

export default function HomeScreen() {
  const deviceId = useAppStore((s) => s.deviceId);
  const activeGroupCode = useAppStore((s) => s.activeGroupCode);
  const isAnonymous = useAppStore((s) => s.isAnonymous);
  const toggleAnonymous = useAppStore((s) => s.toggleAnonymous);

  const { data: ratings, isLoading, isError, refetch } = useRatings(activeGroupCode ?? '');

  const myRatings = ratings?.filter(
    (r) => r.deviceID === deviceId || (isAnonymous && r.isAnonymous)
  ) ?? [];

  const handleAnonymousToggle = () => {
    Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light);
    toggleAnonymous();
  };

  if (!activeGroupCode) {
    return (
      <View className="flex-1 items-center justify-center bg-background px-6">
        <Text className="text-2xl font-bold text-foreground mb-2">I miei voti</Text>
        <Text className="text-base text-muted text-center">
          Entra in un gruppo dalla tab Gruppi per vedere i tuoi voti.
        </Text>
      </View>
    );
  }

  return (
    <View className="flex-1 bg-background">
      {/* Header */}
      <View className="px-5 pt-14 pb-4">
        <Text className="text-3xl font-bold text-foreground">I miei voti</Text>
        <Text className="text-sm text-muted mt-1">Gruppo: {activeGroupCode}</Text>
      </View>

      {/* Anonymous Toggle */}
      <Pressable
        onPress={handleAnonymousToggle}
        className="mx-5 mb-4 flex-row items-center justify-between bg-surface rounded-xl px-4 py-3"
      >
        <Text className="text-base text-foreground">Modalità Anonima</Text>
        <View
          className={`w-12 h-6 rounded-full justify-center ${
            isAnonymous ? 'bg-primary' : 'bg-muted'
          }`}
        >
          <View
            className={`w-5 h-5 rounded-full bg-primary-foreground mx-0.5 ${
              isAnonymous ? 'self-end' : 'self-start'
            }`}
          />
        </View>
      </Pressable>

      {/* Lista voti */}
      {isLoading ? (
        <ActivityIndicator className="mt-10" color="#6d28d9" />
      ) : isError ? (
        <Pressable onPress={() => refetch()} className="items-center mt-10">
          <Text className="text-accent text-base">Errore nel caricamento. Riprova.</Text>
        </Pressable>
      ) : (
        <FlatList
          data={myRatings}
          keyExtractor={(item) => item._id}
          contentContainerStyle={{ paddingHorizontal: 20, paddingBottom: 40 }}
          renderItem={({ item }) => <RatingCard rating={item} />}
          ListEmptyComponent={
            <Text className="text-center text-muted mt-10">
              Nessun voto ancora. Vai nella tab Gruppi per iniziare!
            </Text>
          }
        />
      )}
    </View>
  );
}
