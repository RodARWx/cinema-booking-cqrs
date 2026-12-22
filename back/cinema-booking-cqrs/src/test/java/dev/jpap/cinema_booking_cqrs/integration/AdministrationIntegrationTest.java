package dev.jpap.cinema_booking_cqrs.integration;

import dev.jpap.cinema_booking_cqrs.application.query.BoxOfficeReportQueryPort;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.infrastructure.readmodel.MovieRatingSummary;
import dev.jpap.cinema_booking_cqrs.infrastructure.readmodel.ReadModelKeys;
import dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.ondemand.ReadModelRebuilder;
import dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.scheduled.BoxOfficeReportScheduledJob;
import dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.scheduled.TopRatedMoviesScheduledJob;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
class AdministrationIntegrationTest {

	private static final ZoneId TIME_ZONE = ZoneId.of("America/Guayaquil");
	private static final long STANDARD_AUDITORIUM_ID = 7;

	@Autowired
	private MockMvcTester mockMvcTester;
	@Autowired
	private ApplicationContext applicationContext;
	@Autowired
	private JdbcClient jdbcClient;
	@Autowired
	private StringRedisTemplate stringRedisTemplate;
	@Autowired
	private ReadModelRebuilder readModelRebuilder;
	@Autowired
	private BoxOfficeReportScheduledJob boxOfficeReportScheduledJob;
	@Autowired
	private TopRatedMoviesScheduledJob topRatedMoviesScheduledJob;
	@Autowired
	private BoxOfficeReportQueryPort boxOfficeReportQueryPort;
	@Autowired
	private JsonMapper jsonMapper;

	private ScreeningId screeningId;

	@BeforeEach
	void insertScreening() {
		screeningId = TestScreenings.insertScreening(
				jdbcClient, 1, STANDARD_AUDITORIUM_ID, Instant.now().plus(Duration.ofDays(60)));
		readModelRebuilder.rebuild();
	}

	@Test
	void shouldNotCreateKafkaBeansInImmediateMode() {
		assertThat(applicationContext.getBeanNamesForType(KafkaTemplate.class)).isEmpty();
		assertThat(mockMvcTester.get().uri("/api/administration/synchronization/status"))
				.hasStatus(HttpStatus.OK)
				.bodyJson().extractingPath("$.mode").isEqualTo("IMMEDIATE");
	}

	@Test
	void shouldReportSeatsThatOnlyExistInRedis() {
		assertThat(findConsistency()).bodyJson().extractingPath("$.consistent").isEqualTo(true);

		stringRedisTemplate.opsForSet().add("cinema:seat-map:%d:taken-seats".formatted(screeningId.value()), "C4");

		assertThat(findConsistency()).bodyJson().extractingPath("$.consistent").isEqualTo(false);
		assertThat(findConsistency()).bodyJson().extractingPath("$.unexpectedInRedis").asArray().containsExactly("C4");
	}

	@Test
	void shouldStoreTodayBoxOfficeReportForEveryCinemaComplex() {
		boxOfficeReportScheduledJob.updateTodayReport();

		assertThat(boxOfficeReportQueryPort.findBoxOfficeReport(LocalDate.now(TIME_ZONE)))
				.hasSize(3)
				.allSatisfy(cinemaComplex -> assertThat(cinemaComplex.screenings()).isNotEmpty());
	}

	@Test
	void shouldRecalculateTopRatedMoviesAndRebuildRatingKeysFromPostgres() {
		jdbcClient.sql("delete from movie_rating").update();
		Instant startedAt = Instant.now().minus(Duration.ofHours(2));
		ScreeningId firstMovieScreening = TestScreenings.insertScreening(
				jdbcClient, 1, STANDARD_AUDITORIUM_ID, startedAt);
		ScreeningId secondMovieScreening = TestScreenings.insertScreening(
				jdbcClient, 2, STANDARD_AUDITORIUM_ID, startedAt.plusSeconds(60));
		insertConfirmedPurchase(1, firstMovieScreening);
		insertConfirmedPurchase(2, firstMovieScreening);
		insertConfirmedPurchase(2, secondMovieScreening);

		assertThat(postMovieRating(1, firstMovieScreening, 5)).hasStatus(HttpStatus.CREATED);
		assertThat(postMovieRating(2, firstMovieScreening, 4)).hasStatus(HttpStatus.CREATED);
		assertThat(postMovieRating(2, secondMovieScreening, 3)).hasStatus(HttpStatus.CREATED);

		topRatedMoviesScheduledJob.updateTopRatedMovies();

		assertThat(stringRedisTemplate.opsForZSet().reverseRange(ReadModelKeys.TOP_RATED_MOVIES, 0, -1))
				.containsExactly("1", "2");
		assertThat(stringRedisTemplate.opsForZSet().score(ReadModelKeys.TOP_RATED_MOVIES, "1")).isEqualTo(4.5);
		assertThat(stringRedisTemplate.opsForZSet().score(ReadModelKeys.TOP_RATED_MOVIES, "2")).isEqualTo(3.0);

		stringRedisTemplate.delete(ReadModelKeys.TOP_RATED_MOVIES);
		stringRedisTemplate.delete(ReadModelKeys.movieRatingSummary(1));
		stringRedisTemplate.delete(ReadModelKeys.movieRatings(1));

		assertThat(mockMvcTester.post().uri("/api/administration/read-models/rebuild"))
				.hasStatus(HttpStatus.OK);

		assertThat(stringRedisTemplate.opsForHash().size(ReadModelKeys.MOVIE_TITLES)).isEqualTo(4);
		assertThat(stringRedisTemplate.opsForHash().size(ReadModelKeys.movieRatings(1))).isEqualTo(2);
		assertThat(stringRedisTemplate.opsForHash().size(ReadModelKeys.movieRatings(2))).isEqualTo(1);
		MovieRatingSummary firstSummary = jsonMapper.readValue(
				stringRedisTemplate.opsForValue().get(ReadModelKeys.movieRatingSummary(1)),
				MovieRatingSummary.class);
		assertThat(firstSummary.averageRating()).isEqualTo(4.5);
		assertThat(firstSummary.ratingCount()).isEqualTo(2);
		MovieRatingSummary unratedSummary = jsonMapper.readValue(
				stringRedisTemplate.opsForValue().get(ReadModelKeys.movieRatingSummary(3)),
				MovieRatingSummary.class);
		assertThat(unratedSummary.averageRating()).isEqualTo(0.0);
		assertThat(unratedSummary.ratingCount()).isEqualTo(0);
		assertThat(stringRedisTemplate.opsForZSet().reverseRange(ReadModelKeys.TOP_RATED_MOVIES, 0, -1))
				.containsExactly("1", "2");
	}

	private void insertConfirmedPurchase(long customerId, ScreeningId targetScreeningId) {
		jdbcClient.sql("""
				insert into ticket_purchase (id, customer_id, screening_id, total, status, purchased_at)
				values (:id, :customerId, :screeningId, 5.50, 'CONFIRMED', :purchasedAt)
				""")
				.param("id", UUID.randomUUID())
				.param("customerId", customerId)
				.param("screeningId", targetScreeningId.value())
				.param("purchasedAt", Instant.now().minus(Duration.ofDays(1)).atOffset(ZoneOffset.UTC))
				.update();
	}

	private MvcTestResult postMovieRating(long customerId, ScreeningId targetScreeningId, int stars) {
		return mockMvcTester.post().uri("/api/movie-ratings")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"customerId\":%d,\"screeningId\":%d,\"stars\":%d}"
						.formatted(customerId, targetScreeningId.value(), stars))
				.exchange();
	}

	private MvcTestResult findConsistency() {
		return mockMvcTester.get()
				.uri("/api/administration/diagnostics/screenings/{id}/consistency", screeningId.value())
				.exchange();
	}

}
