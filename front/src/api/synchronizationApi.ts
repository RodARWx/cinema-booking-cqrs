import { getJson, postJson } from './httpClient.ts'
import type {
  CinemaComplexBoxOfficeView,
  MovieRatingConsistencyView,
  ReadModelRebuildSummary,
  ScreeningConsistencyView,
  SynchronizationStatusView,
} from './synchronizationViews.ts'

export function fetchSynchronizationStatus(): Promise<SynchronizationStatusView> {
  return getJson('/api/administration/synchronization/status')
}

export function rebuildReadModels(): Promise<ReadModelRebuildSummary> {
  return postJson('/api/administration/read-models/rebuild', {})
}

export function fetchScreeningConsistency(screeningId: number): Promise<ScreeningConsistencyView> {
  return getJson(`/api/administration/diagnostics/screenings/${screeningId}/consistency`)
}

export function fetchMovieRatingConsistency(movieId: number): Promise<MovieRatingConsistencyView> {
  return getJson(`/api/administration/diagnostics/movies/${movieId}/ratings-consistency`)
}

export function fetchBoxOfficeReport(date: string): Promise<CinemaComplexBoxOfficeView[]> {
  return getJson(`/api/box-office-reports?date=${date}`)
}
