import { useQuery } from '@tanstack/react-query';
import { getNoteWall, NoteItem } from '../services/atlas/endpoints';

export type { NoteItem };

/**
 * Feed globale anonimizzato per il Note Wall.
 * Se isAnonymous è true, il deviceID viene mascherato lato UI.
 */
export const useNoteWall = (groupID: string) => {
  return useQuery<NoteItem[]>({
    queryKey: ['notewall', groupID],
    queryFn: () => getNoteWall(groupID),
    enabled: !!groupID,
    // Refresh automatico ogni 30 secondi per mantenere il feed live
    refetchInterval: 30_000,
  });
};
