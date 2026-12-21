package dev.jpap.cinema_booking_cqrs.domain.catalog;

public record MovieId(long value) {

	public MovieId {
		if (value <= 0) {
			throw new IllegalArgumentException("MovieId must be positive");
		}
	}

}
