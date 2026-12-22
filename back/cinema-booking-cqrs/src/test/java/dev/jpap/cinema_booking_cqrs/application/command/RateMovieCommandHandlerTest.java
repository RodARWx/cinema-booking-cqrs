package dev.jpap.cinema_booking_cqrs.application.command;

import dev.jpap.cinema_booking_cqrs.application.correlation.CorrelationContext;
import dev.jpap.cinema_booking_cqrs.domain.catalog.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.catalog.ScreeningFormat;
import dev.jpap.cinema_booking_cqrs.domain.catalog.SeatLayout;
import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.exception.InvalidRatingStarsException;
import dev.jpap.cinema_booking_cqrs.domain.exception.ScreeningNotStartedYetException;
import dev.jpap.cinema_booking_cqrs.domain.exception.TicketPurchaseNotConfirmedForScreeningException;
import dev.jpap.cinema_booking_cqrs.domain.port.CustomerRepository;
import dev.jpap.cinema_booking_cqrs.domain.port.DomainEventPublisher;
import dev.jpap.cinema_booking_cqrs.domain.port.MovieRatingRepository;
import dev.jpap.cinema_booking_cqrs.domain.port.ScreeningRepository;
import dev.jpap.cinema_booking_cqrs.domain.port.TicketPurchaseRepository;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRating;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRatingId;
import dev.jpap.cinema_booking_cqrs.domain.rating.RatingStars;
import dev.jpap.cinema_booking_cqrs.domain.screening.Screening;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.domain.shared.DomainEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateMovieCommandHandlerTest {

	private static final MovieId MOVIE_ID = new MovieId(1L);
	private static final CustomerId CUSTOMER_ID = new CustomerId(1L);
	private static final ScreeningId SCREENING_ID = new ScreeningId(1000L);
	private static final Instant SCREENING_START = Instant.parse("2026-12-22T08:00:00Z");
	private static final Instant RATED_AT = Instant.parse("2026-12-22T10:00:00Z");

	@Mock
	private TransactionalCommandExecution commandExecution;
	@Mock
	private CustomerRepository customerRepository;
	@Mock
	private ScreeningRepository screeningRepository;
	@Mock
	private TicketPurchaseRepository ticketPurchaseRepository;
	@Mock
	private MovieRatingRepository movieRatingRepository;

	private final List<DomainEvent> publishedEvents = new ArrayList<>();
	private RateMovieCommandHandler handler;

	@BeforeEach
	void setUp() {
		publishedEvents.clear();
		DomainEventPublisher domainEventPublisher = events -> publishedEvents.addAll(events);
		handler = new RateMovieCommandHandler(
				commandExecution,
				customerRepository,
				screeningRepository,
				ticketPurchaseRepository,
				movieRatingRepository,
				domainEventPublisher,
				Clock.fixed(RATED_AT, ZoneOffset.UTC));

		doAnswer(invocation -> {
			((Runnable) invocation.getArgument(2)).run();
			return null;
		}).when(commandExecution).execute(anyString(), anyString(), any(Runnable.class));

		when(customerRepository.exists(CUSTOMER_ID)).thenReturn(true);
	}

	@AfterEach
	void clearCorrelationContext() {
		CorrelationContext.clear();
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 5 })
	void shouldStoreValidRatingAndPublishMovieRatedEvent(int stars) {
		stubStartedScreening();
		stubConfirmedPurchase();
		when(movieRatingRepository.findByCustomerIdAndMovieId(CUSTOMER_ID, MOVIE_ID)).thenReturn(Optional.empty());

		MovieRatingId ratingId = handler.rateMovie(command(stars));

		verify(movieRatingRepository).save(any(MovieRating.class));
		assertThat(publishedEvents).singleElement().isInstanceOfSatisfying(MovieRated.class, event -> {
			assertThat(event.eventId()).isNotNull();
			assertThat(event.occurredAt()).isEqualTo(RATED_AT);
			assertThat(event.movieRatingId()).isEqualTo(ratingId);
			assertThat(event.movieId()).isEqualTo(MOVIE_ID);
			assertThat(event.customerId()).isEqualTo(CUSTOMER_ID);
			assertThat(event.screeningId()).isEqualTo(SCREENING_ID);
			assertThat(event.stars()).isEqualTo(stars);
			assertThat(event.ratedAt()).isEqualTo(RATED_AT);
			assertThat(event.aggregateId()).isEqualTo("1");
		});
	}

	@Test
	void shouldRejectCustomerWithoutConfirmedPurchase() {
		stubStartedScreening();
		when(ticketPurchaseRepository.existsConfirmedPurchaseForScreening(CUSTOMER_ID, SCREENING_ID))
				.thenReturn(false);

		assertThatExceptionOfType(TicketPurchaseNotConfirmedForScreeningException.class)
				.isThrownBy(() -> handler.rateMovie(command(4)));

		verify(movieRatingRepository, never()).save(any(MovieRating.class));
		assertThat(publishedEvents).isEmpty();
	}

	@Test
	void shouldRejectRatingBeforeScreeningStarts() {
		when(screeningRepository.findById(SCREENING_ID))
				.thenReturn(Optional.of(screening(RATED_AT.plusSeconds(60))));

		assertThatExceptionOfType(ScreeningNotStartedYetException.class)
				.isThrownBy(() -> handler.rateMovie(command(4)));

		verify(ticketPurchaseRepository, never())
				.existsConfirmedPurchaseForScreening(CUSTOMER_ID, SCREENING_ID);
		verify(movieRatingRepository, never()).save(any(MovieRating.class));
		assertThat(publishedEvents).isEmpty();
	}

	@Test
	void shouldRejectStarsOutsideOneToFive() {
		stubStartedScreening();
		stubConfirmedPurchase();

		for (int stars : List.of(0, 6)) {
			assertThatExceptionOfType(InvalidRatingStarsException.class)
					.isThrownBy(() -> handler.rateMovie(command(stars)));
		}

		verify(movieRatingRepository, never()).save(any(MovieRating.class));
		assertThat(publishedEvents).isEmpty();
	}

	@Test
	void shouldReplaceExistingCustomerMovieRatingAndPublishReplacement() {
		stubStartedScreening();
		stubConfirmedPurchase();
		MovieRatingId existingId = MovieRatingId.generate();
		Instant originalRatedAt = RATED_AT.minusSeconds(60);
		MovieRating existingRating = MovieRating.submit(
				existingId,
				MOVIE_ID,
				CUSTOMER_ID,
				SCREENING_ID,
				new RatingStars(2),
				originalRatedAt);
		MovieRated originalEvent = (MovieRated) existingRating.releaseRegisteredEvents().getFirst();
		when(movieRatingRepository.findByCustomerIdAndMovieId(CUSTOMER_ID, MOVIE_ID))
				.thenReturn(Optional.of(existingRating));

		MovieRatingId returnedId = handler.rateMovie(command(4));

		assertThat(returnedId).isEqualTo(existingId);
		assertThat(existingRating.stars()).isEqualTo(new RatingStars(4));
		assertThat(existingRating.ratedAt()).isEqualTo(RATED_AT);
		verify(movieRatingRepository).save(existingRating);
		assertThat(publishedEvents).singleElement().isInstanceOfSatisfying(MovieRated.class, event -> {
			assertThat(event.eventId()).isNotEqualTo(originalEvent.eventId());
			assertThat(event.occurredAt()).isEqualTo(RATED_AT);
			assertThat(event.movieRatingId()).isEqualTo(existingId);
			assertThat(event.movieId()).isEqualTo(MOVIE_ID);
			assertThat(event.customerId()).isEqualTo(CUSTOMER_ID);
			assertThat(event.screeningId()).isEqualTo(SCREENING_ID);
			assertThat(event.stars()).isEqualTo(4);
			assertThat(event.ratedAt()).isEqualTo(RATED_AT);
			assertThat(event.aggregateId()).isEqualTo("1");
		});
	}

	private static RateMovieCommand command(int stars) {
		return new RateMovieCommand(CUSTOMER_ID, SCREENING_ID, stars);
	}

	private void stubConfirmedPurchase() {
		when(ticketPurchaseRepository.existsConfirmedPurchaseForScreening(CUSTOMER_ID, SCREENING_ID))
				.thenReturn(true);
	}

	private void stubStartedScreening() {
		when(screeningRepository.findById(SCREENING_ID)).thenReturn(Optional.of(screening(SCREENING_START)));
	}

	private static Screening screening(Instant startsAt) {
		return new Screening(
				SCREENING_ID,
				MOVIE_ID,
				ScreeningFormat.STANDARD,
				new SeatLayout(10, 12),
				startsAt,
				List.of());
	}

}
