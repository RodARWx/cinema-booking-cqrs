package dev.jpap.cinema_booking_cqrs.domain.rating;

import dev.jpap.cinema_booking_cqrs.domain.catalog.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.exception.InvalidRatingStarsException;
import dev.jpap.cinema_booking_cqrs.domain.exception.ScreeningNotStartedYetException;
import dev.jpap.cinema_booking_cqrs.domain.screening.Screening;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.CURRENT_TIME;
import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.CUSTOMER_ID;
import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.SCREENING_START;
import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.vipScreening;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class MovieRatingTest {

	private static final MovieId MOVIE_ID = new MovieId(1L);

	@Test
	void shouldSubmitRatingAndRegisterMovieRatedEvent() {
		MovieRatingId movieRatingId = MovieRatingId.generate();
		ScreeningId screeningId = new ScreeningId(10L);
		Instant ratedAt = SCREENING_START.plusSeconds(60);

		MovieRating movieRating = MovieRating.submit(
				movieRatingId,
				MOVIE_ID,
				CUSTOMER_ID,
				screeningId,
				new RatingStars(5),
				ratedAt);

		assertThat(movieRating.stars()).isEqualTo(new RatingStars(5));
		assertThat(movieRating.releaseRegisteredEvents()).singleElement()
				.isInstanceOfSatisfying(MovieRated.class, event -> {
					assertThat(event.movieRatingId()).isEqualTo(movieRatingId);
					assertThat(event.movieId()).isEqualTo(MOVIE_ID);
					assertThat(event.customerId()).isEqualTo(CUSTOMER_ID);
					assertThat(event.screeningId()).isEqualTo(screeningId);
					assertThat(event.stars()).isEqualTo(5);
					assertThat(event.ratedAt()).isEqualTo(ratedAt);
					assertThat(event.aggregateId()).isEqualTo("1");
				});
	}

	@Test
	void shouldReplaceExistingRatingAndRegisterNewMovieRatedEvent() {
		MovieRating movieRating = MovieRating.submit(
				MovieRatingId.generate(),
				MOVIE_ID,
				CUSTOMER_ID,
				new ScreeningId(10L),
				new RatingStars(3),
				SCREENING_START.plusSeconds(60));
		movieRating.releaseRegisteredEvents();

		ScreeningId laterScreeningId = new ScreeningId(11L);
		Instant updatedRatedAt = SCREENING_START.plusSeconds(3600);
		movieRating.replaceWith(laterScreeningId, new RatingStars(4), updatedRatedAt);

		assertThat(movieRating.stars()).isEqualTo(new RatingStars(4));
		assertThat(movieRating.screeningId()).isEqualTo(laterScreeningId);
		assertThat(movieRating.ratedAt()).isEqualTo(updatedRatedAt);
		assertThat(movieRating.releaseRegisteredEvents()).singleElement()
				.isInstanceOfSatisfying(MovieRated.class, event -> {
					assertThat(event.movieRatingId()).isEqualTo(movieRating.id());
					assertThat(event.stars()).isEqualTo(4);
					assertThat(event.screeningId()).isEqualTo(laterScreeningId);
				});
	}

	@Test
	void shouldRejectRatingStarsOutsideOneToFive() {
		assertThatExceptionOfType(InvalidRatingStarsException.class)
				.isThrownBy(() -> new RatingStars(0));
		assertThatExceptionOfType(InvalidRatingStarsException.class)
				.isThrownBy(() -> new RatingStars(6));
	}

	@Test
	void shouldRejectScreeningBeforeItStarts() {
		Screening screening = vipScreening();

		assertThatExceptionOfType(ScreeningNotStartedYetException.class)
				.isThrownBy(() -> screening.verifyHasStarted(CURRENT_TIME));
	}

}
