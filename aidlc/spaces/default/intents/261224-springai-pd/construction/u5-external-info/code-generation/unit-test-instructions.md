# Unit Test Instructions: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Test-after methodology.

## Unit-scoped command
`./mvnw -B verify -Dtest='com.travelassistant.externalinfo.*Test' -DfailIfNoTests=false`

## Test components
- WeatherAdapterTest: happy path + failure (timeout, 429, 5xx)
- HotelAdapterTest: happy path + failure + no hotels at rating
- AttractionAdapterTest: happy path + failure
- OnlineInfoTest: independent failure handling (one source fails, others succeed)

## Coverage
JaCoCo check bound to `verify`; 80% line coverage threshold for identity and chat packages (U1). External info package inherits the standard strategy.
