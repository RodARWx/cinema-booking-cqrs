package dev.jpap.cinema_booking_cqrs.infrastructure.persistence;

import dev.jpap.cinema_booking_cqrs.domain.catalog.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.port.MovieRatingRepository;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRating;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRatingId;
import dev.jpap.cinema_booking_cqrs.domain.rating.RatingStars;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
class MovieRatingPersistenceAdapter implements MovieRatingRepository {

	private final MovieRatingJpaRepository movieRatingJpaRepository;

	MovieRatingPersistenceAdapter(MovieRatingJpaRepository movieRatingJpaRepository) {
		this.movieRatingJpaRepository = movieRatingJpaRepository;
	}

	@Override
	public Optional<MovieRating> findByCustomerIdAndMovieId(CustomerId customerId, MovieId movieId) {
		return movieRatingJpaRepository.findByCustomerIdAndMovieId(customerId.value(), movieId.value())
				.map(MovieRatingPersistenceAdapter::toDomain);
	}

	@Override
	public List<MovieRating> findByMovieId(MovieId movieId) {
		return movieRatingJpaRepository.findAllByMovieId(movieId.value()).stream()
				.map(MovieRatingPersistenceAdapter::toDomain)
				.toList();
	}

	@Override
	public void save(MovieRating movieRating) {
		movieRatingJpaRepository.findById(movieRating.id().value()).ifPresentOrElse(
				storedMovieRating -> storedMovieRating.replaceRating(
						movieRating.screeningId().value(),
						movieRating.stars().value(),
						movieRating.ratedAt()),
				() -> movieRatingJpaRepository.save(toNewEntity(movieRating)));
	}

	private static MovieRating toDomain(MovieRatingJpaEntity movieRating) {
		return MovieRating.restore(
				new MovieRatingId(movieRating.id()),
				new MovieId(movieRating.movieId()),
				new CustomerId(movieRating.customerId()),
				new ScreeningId(movieRating.screeningId()),
				new RatingStars(movieRating.stars()),
				movieRating.ratedAt());
	}

	private static MovieRatingJpaEntity toNewEntity(MovieRating movieRating) {
		return new MovieRatingJpaEntity(
				movieRating.id().value(),
				movieRating.movieId().value(),
				movieRating.customerId().value(),
				movieRating.screeningId().value(),
				movieRating.stars().value(),
				movieRating.ratedAt());
	}

}
