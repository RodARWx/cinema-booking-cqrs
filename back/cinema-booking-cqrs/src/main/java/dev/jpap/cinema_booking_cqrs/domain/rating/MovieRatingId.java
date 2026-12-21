package dev.jpap.cinema_booking_cqrs.domain.rating;

import java.util.Objects;
import java.util.UUID;

public record MovieRatingId(UUID value) {

	public MovieRatingId {
		Objects.requireNonNull(value, "MovieRatingId must not be null");
	}

	public static MovieRatingId generate() {
		return new MovieRatingId(UUID.randomUUID());
	}

	public String abbreviated() {
		return value.toString().substring(0, 8);
	}

}
