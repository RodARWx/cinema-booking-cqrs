package dev.jpap.cinema_booking_cqrs.domain.exception;

import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;

public class ScreeningNotStartedYetException extends BusinessRuleViolationException {

	public ScreeningNotStartedYetException(ScreeningId screeningId) {
		super("Screening has not started yet: " + screeningId.value());
	}

}
