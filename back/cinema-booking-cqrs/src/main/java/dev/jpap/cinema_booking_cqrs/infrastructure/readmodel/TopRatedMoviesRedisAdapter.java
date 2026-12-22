package dev.jpap.cinema_booking_cqrs.infrastructure.readmodel;

import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingView;
import dev.jpap.cinema_booking_cqrs.application.query.TopRatedMovieView;
import dev.jpap.cinema_booking_cqrs.application.query.TopRatedMoviesQueryPort;
import dev.jpap.cinema_booking_cqrs.infrastructure.logging.QueryExecutionLogger;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Repository
class TopRatedMoviesRedisAdapter implements TopRatedMoviesQueryPort {

	private static final Comparator<MovieRatingView> RANKING_ORDER = Comparator
			.comparing(MovieRatingView::averageStars, Comparator.reverseOrder())
			.thenComparing(MovieRatingView::ratingCount, Comparator.reverseOrder())
			.thenComparing(MovieRatingView::movieId);

	private final StringRedisTemplate stringRedisTemplate;
	private final JsonMapper jsonMapper;
	private final QueryExecutionLogger queryExecutionLogger;

	TopRatedMoviesRedisAdapter(
			StringRedisTemplate stringRedisTemplate,
			JsonMapper jsonMapper,
			QueryExecutionLogger queryExecutionLogger) {
		this.stringRedisTemplate = stringRedisTemplate;
		this.jsonMapper = jsonMapper;
		this.queryExecutionLogger = queryExecutionLogger;
	}

	@Override
	public List<TopRatedMovieView> findTopRatedMovies() {
		return queryExecutionLogger.measure("TopRatedMovies", "redis", this::readTopRatedMovies);
	}

	private List<TopRatedMovieView> readTopRatedMovies() {
		Set<ZSetOperations.TypedTuple<String>> rankedEntries =
				stringRedisTemplate.opsForZSet().reverseRangeWithScores(ReadModelKeys.TOP_RATED_MOVIES, 0, -1);
		if (rankedEntries == null || rankedEntries.isEmpty()) {
			return List.of();
		}
		List<MovieRatingView> summaries = rankedEntries.stream()
				.filter(entry -> entry.getValue() != null)
				.map(this::toMovieRatingView)
				.sorted(RANKING_ORDER)
				.toList();
		List<TopRatedMovieView> ranking = new ArrayList<>(summaries.size());
		for (int index = 0; index < summaries.size(); index++) {
			MovieRatingView summary = summaries.get(index);
			ranking.add(new TopRatedMovieView(
					index + 1,
					summary.movieId(),
					summary.movieTitle(),
					summary.averageStars(),
					summary.ratingCount()));
		}
		return ranking;
	}

	private MovieRatingView toMovieRatingView(ZSetOperations.TypedTuple<String> rankedEntry) {
		long movieId = Long.parseLong(rankedEntry.getValue());
		String summaryJson = stringRedisTemplate.opsForValue().get(ReadModelKeys.movieRatingSummary(movieId));
		if (summaryJson != null) {
			return jsonMapper.readValue(summaryJson, MovieRatingView.class);
		}
		double score = rankedEntry.getScore() != null ? rankedEntry.getScore() : 0.0;
		return new MovieRatingView(
				movieId,
				null,
				BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP),
				0);
	}

}
