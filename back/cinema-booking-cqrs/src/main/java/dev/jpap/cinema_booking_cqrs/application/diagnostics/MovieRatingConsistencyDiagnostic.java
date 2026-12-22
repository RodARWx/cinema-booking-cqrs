package dev.jpap.cinema_booking_cqrs.application.diagnostics;

import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingQueryPort;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingView;
import dev.jpap.cinema_booking_cqrs.domain.catalog.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.port.MovieRatingRepository;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRating;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component
public class MovieRatingConsistencyDiagnostic {

	private final MovieRatingRepository movieRatingRepository;
	private final MovieRatingQueryPort movieRatingQueryPort;

	public MovieRatingConsistencyDiagnostic(
			MovieRatingRepository movieRatingRepository,
			MovieRatingQueryPort movieRatingQueryPort) {
		this.movieRatingRepository = movieRatingRepository;
		this.movieRatingQueryPort = movieRatingQueryPort;
	}

	public MovieRatingConsistencyView compareMovieRatings(long movieId) {
		List<MovieRating> postgresRatings = movieRatingRepository.findByMovieId(new MovieId(movieId));
		long postgresRatingCount = postgresRatings.size();
		BigDecimal postgresAverageStars = computeAverageStars(postgresRatings);
		MovieRatingView redisSummary = movieRatingQueryPort.findMovieRating(movieId);
		BigDecimal redisAverageStars = redisSummary.averageStars().setScale(2, RoundingMode.HALF_UP);
		boolean consistent = postgresRatingCount == redisSummary.ratingCount()
				&& postgresAverageStars.compareTo(redisAverageStars) == 0;
		return new MovieRatingConsistencyView(
				movieId,
				consistent,
				postgresAverageStars,
				postgresRatingCount,
				redisAverageStars,
				redisSummary.ratingCount());
	}

	private static BigDecimal computeAverageStars(List<MovieRating> ratings) {
		if (ratings.isEmpty()) {
			return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
		}
		long totalStars = ratings.stream().mapToLong(rating -> rating.stars().value()).sum();
		return BigDecimal.valueOf(totalStars)
				.divide(BigDecimal.valueOf(ratings.size()), 2, RoundingMode.HALF_UP);
	}

}
