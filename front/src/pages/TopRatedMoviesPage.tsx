import RefreshIcon from '@mui/icons-material/Refresh'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import Chip from '@mui/material/Chip'
import Rating from '@mui/material/Rating'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { useCallback } from 'react'
import { fetchTopRatedMovies } from '../api/cinemaApi.ts'
import { useRemoteView } from '../api/useRemoteView.ts'
import LoadingIndicator from '../components/LoadingIndicator.tsx'
import MoviePoster from '../components/MoviePoster.tsx'

export default function TopRatedMoviesPage() {
  const loadTopRatedMovies = useCallback(() => fetchTopRatedMovies(), [])
  const { view: rankedMovies, errorMessage, refresh } = useRemoteView(loadTopRatedMovies)

  return (
    <Stack spacing={3}>
      <Stack direction="row" useFlexGap spacing={2} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
        <Typography variant="h4" component="h1" sx={{ flexGrow: 1 }}>
          Ranking de películas
        </Typography>
        <Button startIcon={<RefreshIcon />} onClick={refresh}>
          Actualizar
        </Button>
      </Stack>
      {errorMessage && <Alert severity="error">{errorMessage}</Alert>}
      {!rankedMovies && !errorMessage && <LoadingIndicator />}
      {rankedMovies && rankedMovies.length === 0 && (
        <Alert severity="info">Aún no hay películas calificadas en Redis.</Alert>
      )}
      {rankedMovies && rankedMovies.length > 0 && (
        <Stack spacing={2}>
          {rankedMovies.map((rankedMovie) => (
            <Card key={rankedMovie.movieId} sx={{ display: 'flex', gap: 2, padding: 2, alignItems: 'center' }}>
              <Chip label={`#${rankedMovie.rank}`} color="primary" sx={{ fontWeight: 700, minWidth: 48 }} />
              <MoviePoster movieId={rankedMovie.movieId} title={rankedMovie.movieTitle} />
              <Box sx={{ flexGrow: 1, minWidth: 0 }}>
                <Typography variant="h6" component="h2">
                  {rankedMovie.movieTitle}
                </Typography>
                <Stack direction="row" spacing={1} sx={{ alignItems: 'center', marginTop: 0.5, flexWrap: 'wrap' }}>
                  <Rating value={rankedMovie.averageStars} precision={0.1} readOnly size="small" />
                  <Typography variant="body2" sx={{ fontWeight: 600 }}>
                    {rankedMovie.averageStars.toFixed(2)}
                  </Typography>
                  <Typography variant="body2" color="textSecondary">
                    ({rankedMovie.ratingCount} {rankedMovie.ratingCount === 1 ? 'calificación' : 'calificaciones'})
                  </Typography>
                </Stack>
              </Box>
            </Card>
          ))}
        </Stack>
      )}
    </Stack>
  )
}
