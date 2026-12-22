package dev.jpap.cinema_booking_cqrs.infrastructure.web;

import dev.jpap.cinema_booking_cqrs.domain.exception.TicketPurchaseNotConfirmedForScreeningException;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import static org.assertj.core.api.Assertions.assertThat;

class MovieRatingExceptionMappingTest {

	@Test
	void shouldMapMissingConfirmedPurchaseToUnprocessableContent() {
		ProblemDetail problemDetail = new ProblemDetailExceptionAdvice().describeBusinessRuleViolation(
				new TicketPurchaseNotConfirmedForScreeningException(
						new CustomerId(1L),
						new ScreeningId(1000L)));

		assertThat(problemDetail.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT.value());
		assertThat(problemDetail.getDetail())
				.isEqualTo("Customer 1 has no confirmed purchase for screening 1000");
	}

}
