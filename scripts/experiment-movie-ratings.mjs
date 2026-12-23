#!/usr/bin/env node

const requestCount = 20;
const seededCustomerIds = [1, 2, 3, 4, 5];
const allowedDelays = new Set(["0s", "2s", "5s"]);

function usage() {
	console.log(`Usage:
  node scripts/experiment-movie-ratings.mjs --screening-id <id> --customer-id <id> [options]
  node scripts/experiment-movie-ratings.mjs --screening-id <id> --multi-customer [options]

Options:
  --base-url <url>          API base URL (default: http://localhost:8080)
  --mode <IMMEDIATE|EVENTUAL>
  --delay <0s|2s|5s>        Label for the backend's configured artificial delay
  --customer-ids <ids>      Comma-separated seeded customer IDs for multi-customer mode
  --stars <1..5>            Fixed score; by default scores cycle through 1..5
  --help

Seed data has customers ${seededCustomerIds.join(", ")} but no confirmed ticket purchases.
Create purchases through POST /api/ticket-purchases and wait until the screening starts.`);
}

function parseArguments(argv) {
	const options = {
		baseUrl: "http://localhost:8080",
		mode: "IMMEDIATE",
		delay: "0s",
		multiCustomer: false,
	};

	for (let index = 0; index < argv.length; index += 1) {
		const argument = argv[index];
		if (argument === "--help") {
			options.help = true;
		} else if (argument === "--multi-customer") {
			options.multiCustomer = true;
		} else if (["--base-url", "--mode", "--delay", "--screening-id", "--customer-id", "--customer-ids", "--stars"].includes(argument)) {
			const value = argv[index + 1];
			if (!value || value.startsWith("--")) {
				throw new Error(`Missing value for ${argument}`);
			}
			index += 1;
			switch (argument) {
				case "--base-url":
					options.baseUrl = value;
					break;
				case "--mode":
					options.mode = value.toUpperCase();
					break;
				case "--delay":
					options.delay = value;
					break;
				case "--screening-id":
					options.screeningId = parsePositiveInteger(value, argument);
					break;
				case "--customer-id":
					options.customerId = parsePositiveInteger(value, argument);
					break;
				case "--customer-ids":
					options.customerIds = value.split(",").map((id) => parsePositiveInteger(id, argument));
					break;
				case "--stars":
					options.stars = parsePositiveInteger(value, argument);
					break;
				default:
					throw new Error(`Unsupported argument ${argument}`);
			}
		} else {
			throw new Error(`Unknown argument ${argument}`);
		}
	}

	return options;
}

function parsePositiveInteger(value, optionName) {
	const parsed = Number(value);
	if (!Number.isSafeInteger(parsed) || parsed < 1) {
		throw new Error(`${optionName} must be a positive integer`);
	}
	return parsed;
}

function validateOptions(options) {
	if (options.help) {
		return;
	}
	if (!options.screeningId) {
		throw new Error("--screening-id is required");
	}
	if (!["IMMEDIATE", "EVENTUAL"].includes(options.mode)) {
		throw new Error("--mode must be IMMEDIATE or EVENTUAL");
	}
	if (!allowedDelays.has(options.delay)) {
		throw new Error("--delay must be 0s, 2s or 5s");
	}
	if (options.stars !== undefined && (options.stars < 1 || options.stars > 5)) {
		throw new Error("--stars must be between 1 and 5");
	}
	if (options.multiCustomer) {
		options.customerIds ??= seededCustomerIds;
		if (options.customerIds.length === 0) {
			throw new Error("--customer-ids must contain at least one ID");
		}
		if (options.customerId !== undefined) {
			throw new Error("Use either --customer-id or --multi-customer, not both");
		}
	} else if (!options.customerId) {
		throw new Error("--customer-id is required unless --multi-customer is used");
	} else if (options.customerIds !== undefined) {
		throw new Error("--customer-ids requires --multi-customer");
	}

	try {
		options.baseUrl = new URL(options.baseUrl).toString().replace(/\/+$/, "");
	} catch {
		throw new Error("--base-url must be a valid URL");
	}
}

function csvRow(values) {
	console.log(values.join(","));
}

async function main() {
	const options = parseArguments(process.argv.slice(2));
	validateOptions(options);
	if (options.help) {
		usage();
		return;
	}

	console.error(
		"Seed notice: customers 1-5 exist, but V1/V2 seed 0 confirmed purchases; " +
			"ratings require a confirmed purchase and an already-started screening.",
	);
	console.error(
		`Mode=${options.mode}, delay label=${options.delay}; configure and restart the backend to apply these settings.`,
	);
	console.error(
		"Single-customer requests replace that customer's score; multi-customer mode rotates IDs " +
			"and still requires each selected customer to have purchased tickets for this screening.",
	);

	csvRow([
		"timestamp",
		"request_index",
		"customer_id",
		"http_status",
		"response_time_ms",
		"rating_sent",
		"mode",
		"delay",
	]);
	const startedAt = performance.now();
	const responseTimes = [];
	let failures = 0;

	for (let index = 0; index < requestCount; index += 1) {
		const customerId = options.multiCustomer
			? options.customerIds[index % options.customerIds.length]
			: options.customerId;
		const stars = options.stars ?? (index % 5) + 1;
		const requestStartedAt = performance.now();
		const timestamp = new Date().toISOString();
		let status = "ERR";

		try {
			const response = await fetch(`${options.baseUrl}/api/movie-ratings`, {
				method: "POST",
				headers: { "content-type": "application/json" },
				body: JSON.stringify({
					screeningId: options.screeningId,
					customerId,
					stars,
				}),
			});
			const responseBody = await response.text();
			status = response.status;
			if (!response.ok) {
				failures += 1;
				console.error(`Request ${index + 1} returned HTTP ${response.status}: ${responseBody}`);
			}
		} catch (error) {
			failures += 1;
			console.error(`Request ${index + 1} failed: ${error.message}`);
		}

		const responseTime = performance.now() - requestStartedAt;
		responseTimes.push(responseTime);
		csvRow([
			timestamp,
			index + 1,
			customerId,
			status,
			responseTime.toFixed(2),
			stars,
			options.mode,
			options.delay,
		]);
	}

	const elapsed = performance.now() - startedAt;
	const sortedTimes = [...responseTimes].sort((left, right) => left - right);
	const average = responseTimes.reduce((total, value) => total + value, 0) / responseTimes.length;
	const p95 = sortedTimes[Math.ceil(0.95 * sortedTimes.length) - 1];
	console.log(
		[
			"summary",
			`requests=${requestCount}`,
			`failures=${failures}`,
			`min_ms=${sortedTimes[0].toFixed(2)}`,
			`avg_ms=${average.toFixed(2)}`,
			`max_ms=${sortedTimes.at(-1).toFixed(2)}`,
			`p95_ms=${p95.toFixed(2)}`,
			`total_elapsed_ms=${elapsed.toFixed(2)}`,
		].join(","),
	);
	if (failures > 0) {
		process.exitCode = 1;
	}
}

main().catch((error) => {
	console.error(error.message);
	usage();
	process.exitCode = 1;
});
