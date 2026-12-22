package dev.jpap.cinema_booking_cqrs.integration;

import dev.jpap.cinema_booking_cqrs.application.projection.ReadModelProjector;
import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.domain.shared.DomainEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(properties = {
		"cinema.synchronization.mode=EVENTUAL",
		"cinema.synchronization.eventual.artificial-delay=300ms"
})
@AutoConfigureMockMvc
class MovieRatingEventualSynchronizationIntegrationTest {

	private static final long VIP_AUDITORIUM_ID = 6;
	private static final long CUSTOMER_ID = 5;
	private static final long MOVIE_ID = 4;
	private static final Duration PROJECTION_TIMEOUT = Duration.ofSeconds(30);

	@Autowired
	private MockMvcTester mockMvcTester;
	@Autowired
	private JdbcClient jdbcClient;
	@Autowired
	private RecordingMovieRatedProjector recordingMovieRatedProjector;

	@Test
	void shouldPublishAndConsumeMovieRatedThroughKafkaWithMovieIdPartitionKey() {
		jdbcClient.sql("delete from movie_rating where customer_id = :customerId and movie_id = :movieId")
				.param("customerId", CUSTOMER_ID)
				.param("movieId", MOVIE_ID)
				.update();
		ScreeningId screeningId = TestScreenings.insertScreening(
				jdbcClient, MOVIE_ID, VIP_AUDITORIUM_ID, Instant.now().minus(Duration.ofHours(2)));
		jdbcClient.sql("""
				insert into ticket_purchase (id, customer_id, screening_id, total, status, purchased_at)
				values (:id, :customerId, :screeningId, 12.00, 'CONFIRMED', :purchasedAt)
				""")
				.param("id", UUID.randomUUID())
				.param("customerId", CUSTOMER_ID)
				.param("screeningId", screeningId.value())
				.param("purchasedAt", Instant.now().minus(Duration.ofDays(1)).atOffset(ZoneOffset.UTC))
				.update();

		assertThat(mockMvcTester.post().uri("/api/movie-ratings")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"customerId\":%d,\"screeningId\":%d,\"stars\":5}"
						.formatted(CUSTOMER_ID, screeningId.value())))
				.hasStatus(HttpStatus.CREATED);

		await().atMost(PROJECTION_TIMEOUT).untilAsserted(() ->
				assertThat(recordingMovieRatedProjector.recordedEvents())
						.filteredOn(event -> event.movieId().value() == MOVIE_ID
								&& event.customerId().value() == CUSTOMER_ID
								&& event.screeningId().equals(screeningId))
						.singleElement()
						.satisfies(event -> assertThat(event.stars()).isEqualTo(5)));
	}

	@TestConfiguration
	static class RecordingProjectorConfiguration {

		@Bean
		RecordingMovieRatedProjector recordingMovieRatedProjector() {
			return new RecordingMovieRatedProjector();
		}

	}

	static class RecordingMovieRatedProjector implements ReadModelProjector {

		private final List<MovieRated> recordedEvents = new CopyOnWriteArrayList<>();

		@Override
		public boolean isInterestedIn(DomainEvent event) {
			return event instanceof MovieRated;
		}

		@Override
		public void project(DomainEvent event) {
			recordedEvents.add((MovieRated) event);
		}

		List<MovieRated> recordedEvents() {
			return recordedEvents;
		}

	}

}
