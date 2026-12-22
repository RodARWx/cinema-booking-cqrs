package dev.jpap.cinema_booking_cqrs.domain.port;

import dev.jpap.cinema_booking_cqrs.domain.catalog.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRating;

import java.util.List;
import java.util.Optional;

public interface MovieRatingRepository {

	Optional<MovieRating> findByCustomerIdAndMovieId(CustomerId customerId, MovieId movieId);

	List<MovieRating> findByMovieId(MovieId movieId);

	void save(MovieRating movieRating);

}
