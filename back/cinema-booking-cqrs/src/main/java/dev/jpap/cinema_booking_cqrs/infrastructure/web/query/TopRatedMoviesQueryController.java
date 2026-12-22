package dev.jpap.cinema_booking_cqrs.infrastructure.web.query;

import dev.jpap.cinema_booking_cqrs.application.query.TopRatedMovieView;
import dev.jpap.cinema_booking_cqrs.application.query.TopRatedMoviesQueryPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
class TopRatedMoviesQueryController {

	private final TopRatedMoviesQueryPort topRatedMoviesQueryPort;

	TopRatedMoviesQueryController(TopRatedMoviesQueryPort topRatedMoviesQueryPort) {
		this.topRatedMoviesQueryPort = topRatedMoviesQueryPort;
	}

	@GetMapping("/api/top-rated-movies")
	List<TopRatedMovieView> findTopRatedMovies() {
		return topRatedMoviesQueryPort.findTopRatedMovies();
	}

}
