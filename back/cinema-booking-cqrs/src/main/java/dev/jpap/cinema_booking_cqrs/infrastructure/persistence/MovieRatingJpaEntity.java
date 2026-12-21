package dev.jpap.cinema_booking_cqrs.infrastructure.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "movie_rating")
class MovieRatingJpaEntity {

	@Id
	private UUID id;
	private Long movieId;
	private Long customerId;
	private Long screeningId;
	private Integer stars;
	private Instant ratedAt;
	@Version
	private Long version;

	protected MovieRatingJpaEntity() {
	}

	MovieRatingJpaEntity(
			UUID id,
			Long movieId,
			Long customerId,
			Long screeningId,
			Integer stars,
			Instant ratedAt) {
		this.id = id;
		this.movieId = movieId;
		this.customerId = customerId;
		this.screeningId = screeningId;
		this.stars = stars;
		this.ratedAt = ratedAt;
	}

	void replaceRating(Long updatedScreeningId, Integer updatedStars, Instant updatedRatedAt) {
		this.screeningId = updatedScreeningId;
		this.stars = updatedStars;
		this.ratedAt = updatedRatedAt;
	}

	UUID id() {
		return id;
	}

	Long movieId() {
		return movieId;
	}

	Long customerId() {
		return customerId;
	}

	Long screeningId() {
		return screeningId;
	}

	Integer stars() {
		return stars;
	}

	Instant ratedAt() {
		return ratedAt;
	}

}
