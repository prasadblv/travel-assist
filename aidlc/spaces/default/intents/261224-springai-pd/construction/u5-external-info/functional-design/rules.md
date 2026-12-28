# Business Rules: U5 External Information (weather, hotels, attractions)

> Unit: `u5-external-info` (Bolt B5). The fenced `yaml` block is the source of truth for U5 rules. U1's rules (BR1.4 token checks, BR1.5 public routes) still apply where they touch U5 endpoints; U5 has no public endpoints of its own — it is called only by U3 through contract C8. U5 rule IDs start at BR5.1 so they do not collide with U1's or U3's.

```yaml
rules:
  - id: BR5.1
    statement: Weather is fetched from OpenWeatherMap for the plan dates: current weather plus a forecast entry per date in the travel window.
    category: integration
    applies_to: OnlineInfo.weatherFor (contract C8)
    trigger: a plan needs weather data
    logic: call OpenWeatherMap for the destination and dates; return current conditions and one forecast entry per date; if the call times out, returns 429/5xx, or sends unusable data, return a WeatherSection with unavailable=true and the reason
    violation: not applicable
    source: FR5.1, US5.1
  - id: BR5.2
    statement: Hotels are fetched from Booking.com for a city and minimum rating; only hotels at or above the rating are included.
    category: integration
    applies_to: OnlineInfo.hotelsFor (contract C8)
    trigger: a plan needs hotel data
    logic: call Booking.com for the city and minimumRating; filter to hotels at or above the rating; if none found, return a HotelSection with unavailable=true and reason "none found at this rating"; if the call fails, return unavailable=true with the failure reason
    violation: not applicable
    source: FR5.2, US5.2, AC5.2.1, AC5.2.2
  - id: BR5.3
    statement: Attractions are fetched from Google Places near the destination.
    category: integration
    applies_to: OnlineInfo.attractionsNear (contract C8)
    trigger: a plan needs attraction data
    logic: call Google Places near the destination; return attraction entries with name, type, rating, address, distance; if the call fails, return an AttractionSection with unavailable=true and the failure reason
    violation: not applicable
    source: FR5.3, US5.3
  - id: BR5.4
    statement: Each online source is called independently; one failure does not block the others. A failed source returns a Section with unavailable=true and a reason; the plan is still returned with the other sections filled.
    category: constraint
    applies_to: all three adapters (weather, hotels, attractions)
    trigger: one or more sources fail during plan generation
    logic: call each adapter independently; a failure in one adapter does not prevent the others from being called; the plan includes all sections, each either with data or marked unavailable with its reason (US5.4, AC5.4.1 to AC5.4.4)
    violation: not applicable
    source: US5.4, FR5.4
  - id: BR5.5
    statement: Each adapter has its own timeout; a timeout is treated as a source failure, not a plan failure.
    category: constraint
    applies_to: OpenWeatherMap, Booking.com, Google Places adapters
    trigger: an adapter call exceeds its timeout
    logic: if a call runs past its timeout, treat it as unavailable for that source; continue with the other sources; do not cancel the whole plan
    violation: not applicable
    source: NFR4 (online tool availability at least 99.5%), US5.4
  - id: BR5.6
    statement: No online source data is stored. All results are per-request and ephemeral.
    category: constraint
    applies_to: all adapters and the OnlineInfoResult
    trigger: a source returns data
    logic: the result is returned to U3 as part of the OnlineInfoResult; nothing is written to a database or cache
    violation: not applicable
    source: domain design (ExternalInfo component)
  - id: BR5.7
    statement: The minimum hotel rating ranges from 1 to 5.
    category: constraint
    applies_to: OnlineInfo.hotelsFor
    trigger: a hotel search specifies a minimum rating
    logic: IF minimumRating is outside 1 to 5 THEN refuse (U3 validates before calling; BR2.12); only hotels at or above the rating are returned
    violation: not applicable
    source: AC5.2.1, AC5.2.2, BR2.12
```

## Rules summary

| Rule | Category | Summary | Source |
|---|---|---|---|
| BR5.1 | integration | Weather from OpenWeatherMap for plan dates | FR5.1 |
| BR5.2 | integration | Hotels from Booking.com by city and rating | FR5.2 |
| BR5.3 | integration | Attractions from Google Places near destination | FR5.3 |
| BR5.4 | constraint | Sources independent; one failure doesn't block others | US5.4 |
| BR5.5 | constraint | Each adapter has its own timeout; timeout = source failure | NFR4 |
| BR5.6 | constraint | No source data is stored; per-request only | domain design |
| BR5.7 | constraint | Hotel rating 1 to 5 | AC5.2.1, AC5.2.2 |
