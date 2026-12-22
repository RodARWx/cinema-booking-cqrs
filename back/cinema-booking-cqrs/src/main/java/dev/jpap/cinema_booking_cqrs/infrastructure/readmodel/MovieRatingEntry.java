package dev.jpap.cinema_booking_cqrs.infrastructure.readmodel;

import java.time.Instant;
import java.util.UUID;

public record MovieRatingEntry(
		UUID movieRatingId,
		long customerId,
		long screeningId,
		int stars,
		Instant ratedAt) {
}
