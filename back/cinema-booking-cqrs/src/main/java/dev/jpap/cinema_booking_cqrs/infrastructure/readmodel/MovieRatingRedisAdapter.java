package dev.jpap.cinema_booking_cqrs.infrastructure.readmodel;

import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingQueryPort;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingView;
import dev.jpap.cinema_booking_cqrs.infrastructure.logging.QueryExecutionLogger;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Repository
class MovieRatingRedisAdapter implements MovieRatingQueryPort {

	private final StringRedisTemplate stringRedisTemplate;
	private final JsonMapper jsonMapper;
	private final QueryExecutionLogger queryExecutionLogger;

	MovieRatingRedisAdapter(
			StringRedisTemplate stringRedisTemplate,
			JsonMapper jsonMapper,
			QueryExecutionLogger queryExecutionLogger) {
		this.stringRedisTemplate = stringRedisTemplate;
		this.jsonMapper = jsonMapper;
		this.queryExecutionLogger = queryExecutionLogger;
	}

	@Override
	public MovieRatingView findMovieRating(long movieId) {
		return queryExecutionLogger.measure(
				"MovieRating movie=" + movieId, "redis", () -> readMovieRating(movieId));
	}

	private MovieRatingView readMovieRating(long movieId) {
		String summaryJson = stringRedisTemplate.opsForValue().get(ReadModelKeys.movieRatingSummary(movieId));
		if (summaryJson == null) {
			return new MovieRatingView(movieId, null, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), 0);
		}
		return jsonMapper.readValue(summaryJson, MovieRatingView.class);
	}

}
