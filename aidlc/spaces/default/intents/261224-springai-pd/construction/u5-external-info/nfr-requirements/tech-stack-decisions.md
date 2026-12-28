# Tech Stack Decisions: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `functional-spec` (adapters) and `rules` (BR5.1–BR5.7). Sources: `inception/requirements-analysis/requirements.md` (Technical constraints: Java 21, Spring Boot 4.1.x).

| Area | Decision | Reason |
|---|---|---|
| Language | Java 21 | Project-wide standard |
| Framework | Spring Boot 4.1.x | Project-wide standard |
| HTTP client | JDK `HttpClient` | No additional dependency; built into JDK 21 |
| Third-party APIs | OpenWeatherMap, Booking.com, Google Places | Per FR5.1–FR5.3 |
| No new database | U5 owns no tables | All data from live APIs, per-request and ephemeral |
