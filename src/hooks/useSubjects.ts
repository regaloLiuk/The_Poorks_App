import { useQuery } from '@tanstack/react-query';
import { getSubjectsByGroup, getSubjectById } from '../services/atlas/endpoints';
import { SubjectInstance } from '../types/schema';

/**
 * Recupera tutti i SubjectInstance appartenenti a un gruppo.
 * La queryKey include il groupID per un caching granulare per gruppo.
 */
export const useSubjects = (groupID: string) => {
  return useQuery<SubjectInstance[]>({
    queryKey: ['subjects', groupID],
    queryFn: () => getSubjectsByGroup(groupID),
    // Non ri-fetcha se i dati sono validi da meno di 5 minuti (i soggetti cambiano raramente)
    staleTime: 5 * 60 * 1000,
    enabled: !!groupID,
  });
};

/**
 * Recupera un singolo SubjectInstance per ID.
 */
export const useSubject = (subjectID: string) => {
  return useQuery<SubjectInstance>({
    queryKey: ['subject', subjectID],
    queryFn: () => getSubjectById(subjectID),
    enabled: !!subjectID,
  });
};
