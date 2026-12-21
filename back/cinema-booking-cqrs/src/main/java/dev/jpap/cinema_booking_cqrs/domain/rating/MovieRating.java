package dev.jpap.cinema_booking_cqrs.domain.rating;

import dev.jpap.cinema_booking_cqrs.domain.catalog.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.domain.shared.AggregateRoot;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class MovieRating extends AggregateRoot {

	private final MovieRatingId id;
	private final MovieId movieId;
	private final CustomerId customerId;
	private ScreeningId screeningId;
	private RatingStars stars;
	private Instant ratedAt;

	private MovieRating(
			MovieRatingId id,
			MovieId movieId,
			CustomerId customerId,
			ScreeningId screeningId,
			RatingStars stars,
			Instant ratedAt) {
		this.id = Objects.requireNonNull(id, "MovieRatingId must not be null");
		this.movieId = Objects.requireNonNull(movieId, "MovieId must not be null");
		this.customerId = Objects.requireNonNull(customerId, "CustomerId must not be null");
		this.screeningId = Objects.requireNonNull(screeningId, "ScreeningId must not be null");
		this.stars = Objects.requireNonNull(stars, "RatingStars must not be null");
		this.ratedAt = Objects.requireNonNull(ratedAt, "ratedAt must not be null");
	}

	public static MovieRating submit(
			MovieRatingId id,
			MovieId movieId,
			CustomerId customerId,
			ScreeningId screeningId,
			RatingStars stars,
			Instant ratedAt) {
		MovieRating movieRating = new MovieRating(id, movieId, customerId, screeningId, stars, ratedAt);
		movieRating.registerRatedEvent(ratedAt);
		return movieRating;
	}

	public static MovieRating restore(
			MovieRatingId id,
			MovieId movieId,
			CustomerId customerId,
			ScreeningId screeningId,
			RatingStars stars,
			Instant ratedAt) {
		return new MovieRating(id, movieId, customerId, screeningId, stars, ratedAt);
	}

	public void replaceWith(ScreeningId updatedScreeningId, RatingStars updatedStars, Instant updatedRatedAt) {
		this.screeningId = Objects.requireNonNull(updatedScreeningId, "ScreeningId must not be null");
		this.stars = Objects.requireNonNull(updatedStars, "RatingStars must not be null");
		this.ratedAt = Objects.requireNonNull(updatedRatedAt, "ratedAt must not be null");
		registerRatedEvent(updatedRatedAt);
	}

	private void registerRatedEvent(Instant occurredAt) {
		registerEvent(new MovieRated(
				UUID.randomUUID(),
				occurredAt,
				id,
				movieId,
				customerId,
				screeningId,
				stars.value(),
				ratedAt));
	}

	public MovieRatingId id() {
		return id;
	}

	public MovieId movieId() {
		return movieId;
	}

	public CustomerId customerId() {
		return customerId;
	}

	public ScreeningId screeningId() {
		return screeningId;
	}

	public RatingStars stars() {
		return stars;
	}

	public Instant ratedAt() {
		return ratedAt;
	}

}
