import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useState, type FormEvent } from 'react'
import { fetchMovieRatingConsistency } from '../../api/synchronizationApi.ts'
import type { MovieRatingConsistencyView } from '../../api/synchronizationViews.ts'
import LaboratoryCard from './LaboratoryCard.tsx'

export default function MovieRatingConsistencyCard() {
  const [movieId, setMovieId] = useState('')
  const [consistency, setConsistency] = useState<MovieRatingConsistencyView | null>(null)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  async function compare(event: FormEvent) {
    event.preventDefault()
    setErrorMessage(null)
    try {
      setConsistency(await fetchMovieRatingConsistency(Number(movieId)))
    } catch (error) {
      setConsistency(null)
      setErrorMessage((error as Error).message)
    }
  }

  return (
    <LaboratoryCard
      title="Calificaciones: Postgres vs. Redis"
      description="Compara el promedio y la cantidad de calificaciones de una película en las dos bases."
    >
      <Stack component="form" direction="row" spacing={2} onSubmit={compare}>
        <TextField
          label="Película ID"
          type="number"
          size="small"
          required
          value={movieId}
          onChange={(event) => setMovieId(event.target.value)}
          sx={{ width: 130 }}
        />
        <Button type="submit" variant="contained">
          Comparar
        </Button>
      </Stack>
      {consistency && (
        <>
          <Alert severity={consistency.consistent ? 'success' : 'warning'}>
            Película {consistency.movieId}:{' '}
            {consistency.consistent ? 'las dos bases coinciden' : 'hay diferencias entre Postgres y Redis'}
          </Alert>
          <Typography variant="body2">
            Postgres: promedio {consistency.postgresAverageStars.toFixed(2)} ({consistency.postgresRatingCount}{' '}
            calificaciones)
          </Typography>
          <Typography variant="body2">
            Redis: promedio {consistency.redisAverageStars.toFixed(2)} ({consistency.redisRatingCount} calificaciones)
          </Typography>
        </>
      )}
      {errorMessage && <Alert severity="error">{errorMessage}</Alert>}
    </LaboratoryCard>
  )
}
