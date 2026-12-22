package dev.jpap.cinema_booking_cqrs.infrastructure.readmodel;

public record MovieRatingSummary(
		long movieId,
		String movieTitle,
		double averageRating,
		int ratingCount) {
}
