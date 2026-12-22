package dev.jpap.cinema_booking_cqrs.infrastructure.readmodel;

import dev.jpap.cinema_booking_cqrs.application.projection.ReadModelProjector;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingView;
import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.shared.DomainEvent;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component
@Order(2)
class TopRatedMoviesProjector implements ReadModelProjector {

	private final StringRedisTemplate stringRedisTemplate;
	private final JsonMapper jsonMapper;

	TopRatedMoviesProjector(StringRedisTemplate stringRedisTemplate, JsonMapper jsonMapper) {
		this.stringRedisTemplate = stringRedisTemplate;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public boolean isInterestedIn(DomainEvent event) {
		return event instanceof MovieRated;
	}

	@Override
	public void project(DomainEvent event) {
		if (!(event instanceof MovieRated movieRated)) {
			throw new IllegalArgumentException("Unsupported event " + event.getClass().getSimpleName());
		}
		long movieId = movieRated.movieId().value();
		double averageScore = resolveAverageScore(movieId);
		stringRedisTemplate.opsForZSet().add(
				ReadModelKeys.TOP_RATED_MOVIES,
				Long.toString(movieId),
				averageScore);
	}

	private double resolveAverageScore(long movieId) {
		String summaryJson = stringRedisTemplate.opsForValue().get(ReadModelKeys.movieRatingSummary(movieId));
		if (summaryJson != null) {
			return jsonMapper.readValue(summaryJson, MovieRatingView.class).averageStars().doubleValue();
		}
		List<MovieRatingEntry> entries = stringRedisTemplate.<String, String>opsForHash()
				.values(ReadModelKeys.movieRatings(movieId)).stream()
				.map(entryJson -> jsonMapper.readValue(entryJson, MovieRatingEntry.class))
				.toList();
		if (entries.isEmpty()) {
			return 0.0;
		}
		long totalStars = entries.stream().mapToLong(MovieRatingEntry::stars).sum();
		return BigDecimal.valueOf(totalStars)
				.divide(BigDecimal.valueOf(entries.size()), 2, RoundingMode.HALF_UP)
				.doubleValue();
	}

}
