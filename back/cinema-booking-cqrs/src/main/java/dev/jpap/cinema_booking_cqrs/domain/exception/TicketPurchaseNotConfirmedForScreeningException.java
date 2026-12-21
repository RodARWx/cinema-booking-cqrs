package dev.jpap.cinema_booking_cqrs.domain.exception;

import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;

public class TicketPurchaseNotConfirmedForScreeningException extends BusinessRuleViolationException {

	public TicketPurchaseNotConfirmedForScreeningException(CustomerId customerId, ScreeningId screeningId) {
		super("Customer " + customerId.value() + " has no confirmed purchase for screening " + screeningId.value());
	}

}
