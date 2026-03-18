import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { getRatingsByGroup, createRating, CreateRatingPayload } from '../services/atlas/endpoints';
import { Rating } from '../types/schema';

export const useRatings = (groupID: string) => {
  return useQuery<Rating[]>({
    queryKey: ['ratings', groupID],
    queryFn: () => getRatingsByGroup(groupID),
    enabled: !!groupID,
  });
};

export const useSubmitRating = () => {
  const queryClient = useQueryClient();

  return useMutation<Rating, Error, CreateRatingPayload>({
    mutationFn: createRating,
    onSuccess: () => {
      // Invalida la cache per forzare il re-fetch ("Server State" sync)
      queryClient.invalidateQueries({ queryKey: ['ratings'] });
      queryClient.invalidateQueries({ queryKey: ['notewall'] });
    },
  });
};