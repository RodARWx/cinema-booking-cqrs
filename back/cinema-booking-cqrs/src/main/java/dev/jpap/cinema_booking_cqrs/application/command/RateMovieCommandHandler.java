package dev.jpap.cinema_booking_cqrs.application.command;

import dev.jpap.cinema_booking_cqrs.application.correlation.CorrelationContext;
import dev.jpap.cinema_booking_cqrs.domain.exception.NotFoundException;
import dev.jpap.cinema_booking_cqrs.domain.exception.TicketPurchaseNotConfirmedForScreeningException;
import dev.jpap.cinema_booking_cqrs.domain.port.CustomerRepository;
import dev.jpap.cinema_booking_cqrs.domain.port.DomainEventPublisher;
import dev.jpap.cinema_booking_cqrs.domain.port.MovieRatingRepository;
import dev.jpap.cinema_booking_cqrs.domain.port.ScreeningRepository;
import dev.jpap.cinema_booking_cqrs.domain.port.TicketPurchaseRepository;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRating;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRatingId;
import dev.jpap.cinema_booking_cqrs.domain.rating.RatingStars;
import dev.jpap.cinema_booking_cqrs.domain.screening.Screening;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class RateMovieCommandHandler {

	private final TransactionalCommandExecution commandExecution;
	private final CustomerRepository customerRepository;
	private final ScreeningRepository screeningRepository;
	private final TicketPurchaseRepository ticketPurchaseRepository;
	private final MovieRatingRepository movieRatingRepository;
	private final DomainEventPublisher domainEventPublisher;
	private final Clock clock;

	public RateMovieCommandHandler(
			TransactionalCommandExecution commandExecution,
			CustomerRepository customerRepository,
			ScreeningRepository screeningRepository,
			TicketPurchaseRepository ticketPurchaseRepository,
			MovieRatingRepository movieRatingRepository,
			DomainEventPublisher domainEventPublisher,
			Clock clock) {
		this.commandExecution = commandExecution;
		this.customerRepository = customerRepository;
		this.screeningRepository = screeningRepository;
		this.ticketPurchaseRepository = ticketPurchaseRepository;
		this.movieRatingRepository = movieRatingRepository;
		this.domainEventPublisher = domainEventPublisher;
		this.clock = clock;
	}

	public MovieRatingId rateMovie(RateMovieCommand command) {
		MovieRatingId generatedId = MovieRatingId.generate();
		CorrelationContext.replaceWith(generatedId.value().toString());
		String commandParameters = "customer=%d screening=%d stars=%d".formatted(
				command.customerId().value(),
				command.screeningId().value(),
				command.stars());
		AtomicReference<MovieRatingId> savedRatingId = new AtomicReference<>(generatedId);
		commandExecution.execute("RateMovie", commandParameters, () -> {
			MovieRating movieRating = validateAndStore(generatedId, command);
			savedRatingId.set(movieRating.id());
		});
		return savedRatingId.get();
	}

	private MovieRating validateAndStore(MovieRatingId generatedId, RateMovieCommand command) {
		if (!customerRepository.exists(command.customerId())) {
			throw new NotFoundException("Customer", command.customerId().value());
		}
		Screening screening = screeningRepository.findById(command.screeningId())
				.orElseThrow(() -> new NotFoundException("Screening", command.screeningId().value()));
		Instant ratedAt = clock.instant();
		screening.verifyHasStarted(ratedAt);
		if (!ticketPurchaseRepository.existsConfirmedPurchaseForScreening(command.customerId(), command.screeningId())) {
			throw new TicketPurchaseNotConfirmedForScreeningException(command.customerId(), command.screeningId());
		}
		RatingStars stars = new RatingStars(command.stars());
		MovieRating movieRating = movieRatingRepository
				.findByCustomerIdAndMovieId(command.customerId(), screening.movieId())
				.map(existingRating -> {
					existingRating.replaceWith(command.screeningId(), stars, ratedAt);
					return existingRating;
				})
				.orElseGet(() -> MovieRating.submit(
						generatedId,
						screening.movieId(),
						command.customerId(),
						command.screeningId(),
						stars,
						ratedAt));
		movieRatingRepository.save(movieRating);
		domainEventPublisher.publish(movieRating.releaseRegisteredEvents());
		return movieRating;
	}

}
