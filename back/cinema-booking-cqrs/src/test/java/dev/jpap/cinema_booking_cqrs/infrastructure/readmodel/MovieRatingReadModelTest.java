package dev.jpap.cinema_booking_cqrs.infrastructure.readmodel;

import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingView;
import dev.jpap.cinema_booking_cqrs.application.query.TopRatedMovieView;
import dev.jpap.cinema_booking_cqrs.domain.catalog.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRatingId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.infrastructure.logging.QueryExecutionLogger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.DefaultTypedTuple;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MovieRatingReadModelTest {

	private final Map<String, String> values = new HashMap<>();
	private final Map<String, Map<String, String>> hashes = new HashMap<>();
	private final Map<String, Map<String, Double>> sortedSets = new HashMap<>();

	private MovieRatingProjector movieRatingProjector;
	private TopRatedMoviesProjector topRatedMoviesProjector;
	private MovieRatingRedisAdapter movieRatingRedisAdapter;
	private TopRatedMoviesRedisAdapter topRatedMoviesRedisAdapter;
	private JsonMapper jsonMapper;

	@BeforeEach
	@SuppressWarnings("unchecked")
	void setUp() {
		jsonMapper = JsonMapper.builder().build();
		StringRedisTemplate stringRedisTemplate = mock(StringRedisTemplate.class);
		ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
		HashOperations<String, String, String> hashOperations = mock(HashOperations.class);
		ZSetOperations<String, String> zSetOperations = mock(ZSetOperations.class);

		when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
		when(stringRedisTemplate.<String, String>opsForHash()).thenReturn(hashOperations);
		when(stringRedisTemplate.opsForZSet()).thenReturn(zSetOperations);

		when(valueOperations.get(anyString())).thenAnswer(invocation -> values.get(invocation.getArgument(0)));
		doAnswer(invocation -> {
			values.put(invocation.getArgument(0), invocation.getArgument(1));
			return null;
		}).when(valueOperations).set(anyString(), anyString());

		doAnswer(invocation -> {
			hashes.computeIfAbsent(invocation.getArgument(0), key -> new HashMap<>())
					.put(invocation.getArgument(1), invocation.getArgument(2));
			return null;
		}).when(hashOperations).put(anyString(), anyString(), anyString());

		when(hashOperations.values(anyString())).thenAnswer(invocation -> {
			Map<String, String> entries = hashes.getOrDefault(invocation.getArgument(0), Map.of());
			return new ArrayList<>(entries.values());
		});

		when(zSetOperations.add(anyString(), anyString(), anyDouble())).thenAnswer(invocation -> {
			sortedSets.computeIfAbsent(invocation.getArgument(0), key -> new HashMap<>())
					.put(invocation.getArgument(1), invocation.getArgument(2));
			return true;
		});

		when(zSetOperations.reverseRangeWithScores(anyString(), anyLong(), anyLong())).thenAnswer(invocation -> {
			Map<String, Double> entries = sortedSets.getOrDefault(invocation.getArgument(0), Map.of());
			List<ZSetOperations.TypedTuple<String>> tuples = entries.entrySet().stream()
					.sorted(Map.Entry.<String, Double>comparingByValue(Comparator.reverseOrder()))
					.map(entry -> (ZSetOperations.TypedTuple<String>) new DefaultTypedTuple<>(
							entry.getKey(), entry.getValue()))
					.toList();
			return new LinkedHashSet<>(tuples);
		});

		QueryExecutionLogger queryExecutionLogger = new QueryExecutionLogger();
		movieRatingProjector = new MovieRatingProjector(stringRedisTemplate, jsonMapper);
		topRatedMoviesProjector = new TopRatedMoviesProjector(stringRedisTemplate, jsonMapper);
		movieRatingRedisAdapter = new MovieRatingRedisAdapter(stringRedisTemplate, jsonMapper, queryExecutionLogger);
		topRatedMoviesRedisAdapter = new TopRatedMoviesRedisAdapter(
				stringRedisTemplate, jsonMapper, queryExecutionLogger);
	}

	@Test
	void shouldKeepSameAverageAndCountWhenSameEventIsProjectedTwice() {
		seedSeatMapLayout(10L, "El último faro de Andrómeda");
		MovieRated firstRating = new MovieRated(
				UUID.randomUUID(),
				Instant.parse("2026-12-22T10:00:00Z"),
				MovieRatingId.generate(),
				new MovieId(1L),
				new CustomerId(1L),
				new ScreeningId(10L),
				5,
				Instant.parse("2026-12-22T10:00:00Z"));
		MovieRated secondRating = new MovieRated(
				UUID.randomUUID(),
				Instant.parse("2026-12-22T10:05:00Z"),
				MovieRatingId.generate(),
				new MovieId(1L),
				new CustomerId(2L),
				new ScreeningId(10L),
				4,
				Instant.parse("2026-12-22T10:05:00Z"));

		projectBoth(firstRating);
		projectBoth(secondRating);
		MovieRatingView summaryBeforeDuplicate = movieRatingRedisAdapter.findMovieRating(1L);
		List<TopRatedMovieView> rankingBeforeDuplicate = topRatedMoviesRedisAdapter.findTopRatedMovies();

		projectBoth(secondRating);

		assertThat(movieRatingRedisAdapter.findMovieRating(1L)).isEqualTo(summaryBeforeDuplicate);
		assertThat(summaryBeforeDuplicate.averageStars()).isEqualByComparingTo("4.50");
		assertThat(summaryBeforeDuplicate.ratingCount()).isEqualTo(2L);
		assertThat(summaryBeforeDuplicate.movieTitle()).isEqualTo("El último faro de Andrómeda");
		assertThat(topRatedMoviesRedisAdapter.findTopRatedMovies()).isEqualTo(rankingBeforeDuplicate);
	}

	@Test
	void shouldReplaceCustomerRatingAndRecalculateSummaryAndRanking() {
		seedSeatMapLayout(10L, "El último faro de Andrómeda");
		seedSeatMapLayout(20L, "La casa de los relojes");

		projectBoth(new MovieRated(
				UUID.randomUUID(),
				Instant.parse("2026-12-22T10:00:00Z"),
				MovieRatingId.generate(),
				new MovieId(1L),
				new CustomerId(1L),
				new ScreeningId(10L),
				2,
				Instant.parse("2026-12-22T10:00:00Z")));
		projectBoth(new MovieRated(
				UUID.randomUUID(),
				Instant.parse("2026-12-22T10:01:00Z"),
				MovieRatingId.generate(),
				new MovieId(2L),
				new CustomerId(1L),
				new ScreeningId(20L),
				4,
				Instant.parse("2026-12-22T10:01:00Z")));
		projectBoth(new MovieRated(
				UUID.randomUUID(),
				Instant.parse("2026-12-22T10:02:00Z"),
				MovieRatingId.generate(),
				new MovieId(1L),
				new CustomerId(1L),
				new ScreeningId(10L),
				5,
				Instant.parse("2026-12-22T10:02:00Z")));

		MovieRatingView movieOneSummary = movieRatingRedisAdapter.findMovieRating(1L);
		assertThat(movieOneSummary.averageStars()).isEqualByComparingTo("5.00");
		assertThat(movieOneSummary.ratingCount()).isEqualTo(1L);

		List<TopRatedMovieView> ranking = topRatedMoviesRedisAdapter.findTopRatedMovies();
		assertThat(ranking).hasSize(2);
		assertThat(ranking.getFirst().rank()).isEqualTo(1);
		assertThat(ranking.getFirst().movieId()).isEqualTo(1L);
		assertThat(ranking.getFirst().averageStars()).isEqualByComparingTo("5.00");
		assertThat(ranking.get(1).rank()).isEqualTo(2);
		assertThat(ranking.get(1).movieId()).isEqualTo(2L);
		assertThat(ranking.get(1).averageStars()).isEqualByComparingTo("4.00");
	}

	@Test
	void shouldReturnZeroSummaryWhenMovieHasNoRatings() {
		MovieRatingView summary = movieRatingRedisAdapter.findMovieRating(99L);

		assertThat(summary.movieId()).isEqualTo(99L);
		assertThat(summary.averageStars()).isEqualByComparingTo(BigDecimal.ZERO);
		assertThat(summary.ratingCount()).isZero();
	}

	private void projectBoth(MovieRated event) {
		movieRatingProjector.project(event);
		topRatedMoviesProjector.project(event);
	}

	private void seedSeatMapLayout(long screeningId, String movieTitle) {
		SeatMapLayout layout = new SeatMapLayout(
				screeningId,
				movieTitle,
				"CineCentral Mirador Norte",
				"Sala 1",
				"STANDARD",
				Instant.parse("2026-12-22T09:00:00Z"),
				new BigDecimal("5.50"),
				10,
				12);
		values.put(ReadModelKeys.seatMapLayout(screeningId), jsonMapper.writeValueAsString(layout));
	}

}
