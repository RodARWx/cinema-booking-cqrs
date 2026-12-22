package dev.jpap.cinema_booking_cqrs.application.diagnostics;

import java.math.BigDecimal;

public record MovieRatingConsistencyView(
		long movieId,
		boolean consistent,
		BigDecimal postgresAverageStars,
		long postgresRatingCount,
		BigDecimal redisAverageStars,
		long redisRatingCount) {
}
