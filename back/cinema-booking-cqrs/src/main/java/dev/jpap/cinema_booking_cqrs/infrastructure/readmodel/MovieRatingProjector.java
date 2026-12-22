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
@Order(1)
class MovieRatingProjector implements ReadModelProjector {

	private final StringRedisTemplate stringRedisTemplate;
	private final JsonMapper jsonMapper;

	MovieRatingProjector(StringRedisTemplate stringRedisTemplate, JsonMapper jsonMapper) {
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
		MovieRatingEntry entry = new MovieRatingEntry(
				movieRated.movieRatingId().value(),
				movieRated.customerId().value(),
				movieRated.screeningId().value(),
				movieRated.stars(),
				movieRated.ratedAt());
		stringRedisTemplate.opsForHash().put(
				ReadModelKeys.movieRatings(movieId),
				Long.toString(entry.customerId()),
				jsonMapper.writeValueAsString(entry));

		List<MovieRatingEntry> entries = stringRedisTemplate.<String, String>opsForHash()
				.values(ReadModelKeys.movieRatings(movieId)).stream()
				.map(entryJson -> jsonMapper.readValue(entryJson, MovieRatingEntry.class))
				.toList();
		long ratingCount = entries.size();
		long totalStars = entries.stream().mapToLong(MovieRatingEntry::stars).sum();
		BigDecimal averageStars = ratingCount == 0
				? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
				: BigDecimal.valueOf(totalStars).divide(BigDecimal.valueOf(ratingCount), 2, RoundingMode.HALF_UP);
		String movieTitle = resolveMovieTitle(movieId, movieRated.screeningId().value());
		MovieRatingView summary = new MovieRatingView(movieId, movieTitle, averageStars, ratingCount);
		stringRedisTemplate.opsForValue().set(
				ReadModelKeys.movieRatingSummary(movieId),
				jsonMapper.writeValueAsString(summary));
	}

	private String resolveMovieTitle(long movieId, long screeningId) {
		String layoutJson = stringRedisTemplate.opsForValue().get(ReadModelKeys.seatMapLayout(screeningId));
		if (layoutJson != null) {
			return jsonMapper.readValue(layoutJson, SeatMapLayout.class).movieTitle();
		}
		String existingSummaryJson = stringRedisTemplate.opsForValue().get(ReadModelKeys.movieRatingSummary(movieId));
		if (existingSummaryJson != null) {
			return jsonMapper.readValue(existingSummaryJson, MovieRatingView.class).movieTitle();
		}
		return null;
	}

}
