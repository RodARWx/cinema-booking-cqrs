package dev.jpap.cinema_booking_cqrs.domain.rating;

import dev.jpap.cinema_booking_cqrs.domain.exception.InvalidRatingStarsException;

public record RatingStars(int value) {

	public static final int MINIMUM = 1;
	public static final int MAXIMUM = 5;

	public RatingStars {
		if (value < MINIMUM || value > MAXIMUM) {
			throw new InvalidRatingStarsException(value);
		}
	}

}
