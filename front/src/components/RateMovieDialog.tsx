import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import FormControl from '@mui/material/FormControl'
import InputLabel from '@mui/material/InputLabel'
import MenuItem from '@mui/material/MenuItem'
import Rating from '@mui/material/Rating'
import Select from '@mui/material/Select'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { useEffect, useState } from 'react'
import { rateMovie } from '../api/cinemaApi.ts'
import type { MovieShowtimesView } from '../api/views.ts'
import { useActiveCustomer } from '../customers/activeCustomerContext.ts'
import { formatTime, isInThePast, screeningFormatLabels } from '../formatting/formatters.ts'

interface RateMovieDialogProperties {
  movie: MovieShowtimesView | null
  onClose: () => void
  onRated: () => void
}

export default function RateMovieDialog({ movie, onClose, onRated }: RateMovieDialogProperties) {
  const { customerId } = useActiveCustomer()
  const [selectedScreeningId, setSelectedScreeningId] = useState<number>(0)
  const [stars, setStars] = useState<number>(5)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  useEffect(() => {
    if (!movie) {
      return
    }
    const startedScreening = movie.screenings.find((screening) => isInThePast(screening.startsAt))
    setSelectedScreeningId(startedScreening?.screeningId ?? movie.screenings[0]?.screeningId ?? 0)
    setStars(5)
    setErrorMessage(null)
  }, [movie])

  async function submitRating() {
    if (!movie || selectedScreeningId === 0) {
      return
    }
    setIsSubmitting(true)
    setErrorMessage(null)
    try {
      await rateMovie(selectedScreeningId, customerId, stars)
      onRated()
      onClose()
    } catch (error) {
      setErrorMessage((error as Error).message)
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <Dialog open={movie !== null} onClose={onClose} fullWidth maxWidth="xs">
      <DialogTitle>Calificar {movie?.title}</DialogTitle>
      <DialogContent>
        <Stack spacing={2.5} sx={{ paddingTop: 1 }}>
          {movie && movie.screenings.length > 0 && (
            <FormControl fullWidth size="small">
              <InputLabel id="rating-screening-label">Función</InputLabel>
              <Select
                labelId="rating-screening-label"
                label="Función"
                value={selectedScreeningId}
                onChange={(event) => setSelectedScreeningId(Number(event.target.value))}
              >
                {movie.screenings.map((screening) => (
                  <MenuItem key={screening.screeningId} value={screening.screeningId}>
                    {formatTime(screening.startsAt)} · {screening.auditoriumName} ·{' '}
                    {screeningFormatLabels[screening.screeningFormat]} (#{screening.screeningId})
                  </MenuItem>
                ))}
              </Select>
            </FormControl>
          )}
          <Stack spacing={0.5} sx={{ alignItems: 'center' }}>
            <Typography variant="body2" color="textSecondary">
              Tu calificación (1 a 5 estrellas)
            </Typography>
            <Rating
              size="large"
              value={stars}
              onChange={(_, updatedStars) => {
                if (updatedStars !== null) {
                  setStars(updatedStars)
                }
              }}
            />
          </Stack>
          {errorMessage && <Alert severity="error">{errorMessage}</Alert>}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={isSubmitting}>
          Cancelar
        </Button>
        <Button variant="contained" onClick={submitRating} disabled={isSubmitting || selectedScreeningId === 0}>
          {isSubmitting ? 'Enviando...' : 'Enviar calificación'}
        </Button>
      </DialogActions>
    </Dialog>
  )
}
