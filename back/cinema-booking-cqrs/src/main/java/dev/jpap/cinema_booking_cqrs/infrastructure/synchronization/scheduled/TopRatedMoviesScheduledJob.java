package dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.scheduled;

import dev.jpap.cinema_booking_cqrs.infrastructure.readmodel.ReadModelKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Component
public class TopRatedMoviesScheduledJob {

	private static final Logger JOB_LOGGER = LoggerFactory.getLogger("cinema.JOB");

	private static final String MOVIE_RATINGS_RANKING = """
			select movie.id as movie_id,
			       round(avg(movie_rating.stars)::numeric, 2) as average_rating,
			       count(movie_rating.id) as rating_count
			from movie
			join movie_rating on movie_rating.movie_id = movie.id
			group by movie.id
			order by average_rating desc, rating_count desc, movie.id asc
			""";

	private final JdbcClient jdbcClient;
	private final StringRedisTemplate stringRedisTemplate;

	TopRatedMoviesScheduledJob(JdbcClient jdbcClient, StringRedisTemplate stringRedisTemplate) {
		this.jdbcClient = jdbcClient;
		this.stringRedisTemplate = stringRedisTemplate;
	}

	@Scheduled(cron = "${cinema.synchronization.top-rated-movies.cron}")
	void updateTopRatedMoviesOnSchedule() {
		try {
			updateTopRatedMovies();
		} catch (DataAccessException exception) {
			JOB_LOGGER.error("TopRatedMovies failed cause={}", exception.getClass().getSimpleName());
		}
	}

	public void updateTopRatedMovies() {
		long startedAtNanoseconds = System.nanoTime();
		List<RankedMovie> rankedMovies = jdbcClient.sql(MOVIE_RATINGS_RANKING)
				.query(TopRatedMoviesScheduledJob::readRankedMovie)
				.list();
		if (rankedMovies.isEmpty()) {
			stringRedisTemplate.delete(ReadModelKeys.TOP_RATED_MOVIES);
		} else {
			synchronizeRanking(rankedMovies);
		}
		int totalRatings = rankedMovies.stream().mapToInt(RankedMovie::ratingCount).sum();
		JOB_LOGGER.info("TopRatedMovies movies={} ratings={} total={}ms",
				rankedMovies.size(),
				totalRatings,
				TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAtNanoseconds));
	}

	private void synchronizeRanking(List<RankedMovie> rankedMovies) {
		Set<String> previousMovieIds = stringRedisTemplate.opsForZSet().range(ReadModelKeys.TOP_RATED_MOVIES, 0, -1);
		Set<ZSetOperations.TypedTuple<String>> rankingTuples = rankedMovies.stream()
				.map(rankedMovie -> ZSetOperations.TypedTuple.of(
						Long.toString(rankedMovie.movieId()), rankedMovie.averageRating()))
				.collect(Collectors.toSet());
		stringRedisTemplate.opsForZSet().add(ReadModelKeys.TOP_RATED_MOVIES, rankingTuples);
		if (previousMovieIds != null) {
			Set<String> currentMovieIds = rankedMovies.stream()
					.map(rankedMovie -> Long.toString(rankedMovie.movieId()))
					.collect(Collectors.toSet());
			Object[] staleMovieIds = previousMovieIds.stream()
					.filter(movieId -> !currentMovieIds.contains(movieId))
					.toArray();
			if (staleMovieIds.length > 0) {
				stringRedisTemplate.opsForZSet().remove(ReadModelKeys.TOP_RATED_MOVIES, staleMovieIds);
			}
		}
	}

	private static RankedMovie readRankedMovie(ResultSet resultSet, int rowNumber) throws SQLException {
		return new RankedMovie(
				resultSet.getLong("movie_id"),
				resultSet.getBigDecimal("average_rating").doubleValue(),
				resultSet.getInt("rating_count"));
	}

	private record RankedMovie(long movieId, double averageRating, int ratingCount) {
	}

}
