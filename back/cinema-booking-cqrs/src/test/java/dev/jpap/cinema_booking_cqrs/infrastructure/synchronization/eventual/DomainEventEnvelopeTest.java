package dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.eventual;

import dev.jpap.cinema_booking_cqrs.domain.catalog.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.event.TicketPurchaseCancelled;
import dev.jpap.cinema_booking_cqrs.domain.event.TicketsPurchased;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.purchase.TicketPurchaseId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRatingId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.domain.screening.SeatCode;
import dev.jpap.cinema_booking_cqrs.domain.shared.Money;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DomainEventEnvelopeTest {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	@Test
	void shouldWrapAndUnwrapMovieRatedEvent() {
		MovieRated movieRated = new MovieRated(
				UUID.randomUUID(),
				Instant.parse("2026-12-22T12:00:00Z"),
				MovieRatingId.generate(),
				new MovieId(3L),
				new CustomerId(2L),
				new ScreeningId(1005L),
				5,
				Instant.parse("2026-12-22T12:00:00Z"));

		DomainEventEnvelope envelope = DomainEventEnvelope.wrap(movieRated, "correlation-123", jsonMapper);
		String json = jsonMapper.writeValueAsString(envelope);
		DomainEventEnvelope parsedEnvelope = jsonMapper.readValue(json, DomainEventEnvelope.class);

		assertThat(parsedEnvelope.eventType()).isEqualTo("MovieRated");
		assertThat(parsedEnvelope.aggregateId()).isEqualTo("3");
		assertThat(parsedEnvelope.correlationId()).isEqualTo("correlation-123");
		assertThat(parsedEnvelope.unwrap(jsonMapper)).isEqualTo(movieRated);
	}

	@Test
	void shouldUseMovieIdAsPartitionKeyForMovieRatedAndScreeningIdForTicketEvents() {
		MovieRated movieRated = new MovieRated(
				UUID.randomUUID(),
				Instant.now(),
				MovieRatingId.generate(),
				new MovieId(4L),
				new CustomerId(1L),
				new ScreeningId(1042L),
				4,
				Instant.now());
		TicketsPurchased ticketsPurchased = new TicketsPurchased(
				UUID.randomUUID(),
				Instant.now(),
				TicketPurchaseId.generate(),
				new ScreeningId(1042L),
				new CustomerId(1L),
				List.of(SeatCode.parse("A1")),
				Money.usd("12.00"));
		TicketPurchaseCancelled ticketPurchaseCancelled = new TicketPurchaseCancelled(
				UUID.randomUUID(),
				Instant.now(),
				TicketPurchaseId.generate(),
				new ScreeningId(1088L),
				new CustomerId(1L),
				List.of(SeatCode.parse("A1")));

		assertThat(DomainEventEnvelope.partitionKey(movieRated)).isEqualTo("4");
		assertThat(DomainEventEnvelope.partitionKey(ticketsPurchased)).isEqualTo("1042");
		assertThat(DomainEventEnvelope.partitionKey(ticketPurchaseCancelled)).isEqualTo("1088");
	}

}
