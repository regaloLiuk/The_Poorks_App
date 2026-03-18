import { View, Text } from 'react-native';
import { NoteItem } from '../hooks/useNoteWall';

interface Props {
  note: NoteItem;
  /** True se la nota appartiene al device corrente (solo se non anonima) */
  isOwn: boolean;
}

// Maschera i DeviceID nel feed: mostra solo le ultime 4 cifre
function maskDeviceId(id: string) {
  return `•••${id.slice(-4)}`;
}

/**
 * Card del Note Wall.
 * Se isAnonymous, mostra "Anonimo" al posto del deviceID mascherato.
 */
export function NoteCard({ note, isOwn }: Props) {
  const authorLabel = note.isAnonymous
    ? 'Anonimo'
    : maskDeviceId(note.deviceID);

  const date = new Date(note.createdAt).toLocaleDateString('it-IT', {
    day: '2-digit',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  });

  return (
    <View
      className={`rounded-2xl px-4 py-4 mb-3 ${
        isOwn ? 'bg-primary/10 border border-primary/30' : 'bg-surface'
      }`}
    >
      <View className="flex-row items-center justify-between mb-2">
        <Text className="text-xs font-medium text-muted">{authorLabel}</Text>
        <Text className="text-xs text-muted">{date}</Text>
      </View>

      <Text className="text-sm text-foreground mb-2" numberOfLines={4}>
        {note.note}
      </Text>

      <Text className="text-xs text-muted">
        su <Text className="font-semibold">{note.subjectName}</Text>
      </Text>
    </View>
  );
}
