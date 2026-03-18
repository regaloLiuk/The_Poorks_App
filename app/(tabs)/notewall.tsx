import { View, Text, FlatList, ActivityIndicator } from 'react-native';
import { useAppStore } from '@/src/store/useAppStore';
import { useNoteWall } from '@/src/hooks/useNoteWall';
import { NoteCard } from '@/src/components/NoteCard';

export default function NoteWallScreen() {
  const activeGroupCode = useAppStore((s) => s.activeGroupCode);
  const deviceId = useAppStore((s) => s.deviceId);

  const { data: notes, isLoading, isError } = useNoteWall(activeGroupCode ?? '');

  if (!activeGroupCode) {
    return (
      <View className="flex-1 items-center justify-center bg-background px-6">
        <Text className="text-2xl font-bold text-foreground mb-2">Note Wall</Text>
        <Text className="text-base text-muted text-center">
          Entra in un gruppo dalla tab Gruppi per vedere il feed.
        </Text>
      </View>
    );
  }

  return (
    <View className="flex-1 bg-background">
      {/* Header */}
      <View className="px-5 pt-14 pb-4">
        <Text className="text-3xl font-bold text-foreground">Note Wall</Text>
        <Text className="text-sm text-muted mt-1">
          Feed anonimizzato — {activeGroupCode}
        </Text>
      </View>

      {isLoading ? (
        <ActivityIndicator className="mt-10" color="#6d28d9" />
      ) : isError ? (
        <View className="items-center mt-10">
          <Text className="text-accent text-base">Errore nel caricamento.</Text>
        </View>
      ) : (
        <FlatList
          data={notes}
          keyExtractor={(item) => item._id}
          contentContainerStyle={{ paddingHorizontal: 20, paddingBottom: 40 }}
          renderItem={({ item }) => (
            <NoteCard
              note={item}
              // Evidenzia le proprie note (solo se non anonime)
              isOwn={!item.isAnonymous && item.deviceID === deviceId}
            />
          )}
          ListEmptyComponent={
            <Text className="text-center text-muted mt-10">
              Nessuna nota ancora. Lascia un commento votando!
            </Text>
          }
        />
      )}
    </View>
  );
}
