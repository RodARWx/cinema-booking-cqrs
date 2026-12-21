package dev.jpap.cinema_booking_cqrs.infrastructure.persistence;

import dev.jpap.cinema_booking_cqrs.domain.purchase.TicketPurchaseStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface TicketPurchaseJpaRepository extends JpaRepository<TicketPurchaseJpaEntity, UUID> {

	boolean existsByCustomerIdAndScreeningIdAndStatus(Long customerId, Long screeningId, TicketPurchaseStatus status);

}
