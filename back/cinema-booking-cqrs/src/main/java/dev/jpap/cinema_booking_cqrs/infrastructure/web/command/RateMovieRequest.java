package dev.jpap.cinema_booking_cqrs.infrastructure.web.command;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

record RateMovieRequest(
		@NotNull Long screeningId,
		@NotNull Long customerId,
		@NotNull @Min(1) @Max(5) Integer stars) {
}
