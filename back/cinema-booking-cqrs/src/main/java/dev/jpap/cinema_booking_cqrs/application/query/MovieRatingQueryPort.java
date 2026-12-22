package dev.jpap.cinema_booking_cqrs.application.query;

public interface MovieRatingQueryPort {

	MovieRatingView findMovieRating(long movieId);

}
