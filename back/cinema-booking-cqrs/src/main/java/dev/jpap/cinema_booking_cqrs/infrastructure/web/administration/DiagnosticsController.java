package dev.jpap.cinema_booking_cqrs.infrastructure.web.administration;

import dev.jpap.cinema_booking_cqrs.application.diagnostics.MovieRatingConsistencyDiagnostic;
import dev.jpap.cinema_booking_cqrs.application.diagnostics.MovieRatingConsistencyView;
import dev.jpap.cinema_booking_cqrs.application.diagnostics.ScreeningConsistencyDiagnostic;
import dev.jpap.cinema_booking_cqrs.application.diagnostics.ScreeningConsistencyView;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class DiagnosticsController {

	private final ScreeningConsistencyDiagnostic screeningConsistencyDiagnostic;
	private final MovieRatingConsistencyDiagnostic movieRatingConsistencyDiagnostic;

	DiagnosticsController(
			ScreeningConsistencyDiagnostic screeningConsistencyDiagnostic,
			MovieRatingConsistencyDiagnostic movieRatingConsistencyDiagnostic) {
		this.screeningConsistencyDiagnostic = screeningConsistencyDiagnostic;
		this.movieRatingConsistencyDiagnostic = movieRatingConsistencyDiagnostic;
	}

	@GetMapping("/api/administration/diagnostics/screenings/{screeningId}/consistency")
	ResponseEntity<ScreeningConsistencyView> compareTakenSeats(@PathVariable long screeningId) {
		return ResponseEntity.of(screeningConsistencyDiagnostic.compareTakenSeats(screeningId));
	}

	@GetMapping("/api/administration/diagnostics/movies/{movieId}/ratings-consistency")
	MovieRatingConsistencyView compareMovieRatings(@PathVariable long movieId) {
		return movieRatingConsistencyDiagnostic.compareMovieRatings(movieId);
	}

}
