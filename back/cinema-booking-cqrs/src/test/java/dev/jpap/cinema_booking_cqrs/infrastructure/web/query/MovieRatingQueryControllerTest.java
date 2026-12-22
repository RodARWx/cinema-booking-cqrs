package dev.jpap.cinema_booking_cqrs.infrastructure.web.query;

import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingQueryPort;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingView;
import dev.jpap.cinema_booking_cqrs.application.query.TopRatedMovieView;
import dev.jpap.cinema_booking_cqrs.application.query.TopRatedMoviesQueryPort;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MovieRatingQueryControllerTest {

	@Test
	void shouldReturnMovieRatingFromQueryPort() throws Exception {
		MovieRatingQueryPort movieRatingQueryPort = mock(MovieRatingQueryPort.class);
		when(movieRatingQueryPort.findMovieRating(1L))
				.thenReturn(new MovieRatingView(1L, "El último faro de Andrómeda", new BigDecimal("4.50"), 2L));
		MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new MovieRatingQueryController(movieRatingQueryPort))
				.build();

		mockMvc.perform(get("/api/movies/1/rating"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.movieId").value(1))
				.andExpect(jsonPath("$.movieTitle").value("El último faro de Andrómeda"))
				.andExpect(jsonPath("$.averageStars").value(4.50))
				.andExpect(jsonPath("$.ratingCount").value(2));
	}

	@Test
	void shouldReturnTopRatedMoviesFromQueryPort() throws Exception {
		TopRatedMoviesQueryPort topRatedMoviesQueryPort = mock(TopRatedMoviesQueryPort.class);
		when(topRatedMoviesQueryPort.findTopRatedMovies()).thenReturn(List.of(
				new TopRatedMovieView(1, 1L, "El último faro de Andrómeda", new BigDecimal("4.80"), 5L),
				new TopRatedMovieView(2, 2L, "La casa de los relojes", new BigDecimal("4.00"), 3L)));
		MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TopRatedMoviesQueryController(topRatedMoviesQueryPort))
				.build();

		mockMvc.perform(get("/api/top-rated-movies"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].rank").value(1))
				.andExpect(jsonPath("$[0].movieId").value(1))
				.andExpect(jsonPath("$[0].averageStars").value(4.80))
				.andExpect(jsonPath("$[1].rank").value(2))
				.andExpect(jsonPath("$[1].movieId").value(2));
	}

}
