package dev.jpap.cinema_booking_cqrs.infrastructure.web.query;

import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingQueryPort;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MovieRatingQueryController {

	private final MovieRatingQueryPort movieRatingQueryPort;

	MovieRatingQueryController(MovieRatingQueryPort movieRatingQueryPort) {
		this.movieRatingQueryPort = movieRatingQueryPort;
	}

	@GetMapping("/api/movies/{movieId}/rating")
	MovieRatingView findMovieRating(@PathVariable long movieId) {
		return movieRatingQueryPort.findMovieRating(movieId);
	}

}
