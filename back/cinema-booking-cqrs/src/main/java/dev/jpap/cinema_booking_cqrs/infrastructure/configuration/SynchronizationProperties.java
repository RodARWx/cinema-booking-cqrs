package dev.jpap.cinema_booking_cqrs.infrastructure.configuration;

import dev.jpap.cinema_booking_cqrs.application.projection.SynchronizationMode;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("cinema.synchronization")
public record SynchronizationProperties(
		SynchronizationMode mode,
		Eventual eventual,
		BoxOfficeReport boxOfficeReport,
		TopRatedMovies topRatedMovies,
		boolean rebuildOnStartup) {

	public record Eventual(String topic, String consumerGroup, Duration artificialDelay) {
	}

	public record BoxOfficeReport(String cron) {
	}

	public record TopRatedMovies(String cron) {
	}

}
