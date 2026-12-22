package dev.jpap.cinema_booking_cqrs.application.query;

import java.math.BigDecimal;

public record TopRatedMovieView(
		int rank,
		long movieId,
		String movieTitle,
		BigDecimal averageStars,
		long ratingCount) {
}
