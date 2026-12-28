# Functional Specification: U5 External Information (weather, hotels, attractions)

> Unit: `u5-external-info` (Bolt B5). Source of truth for the online-source adapters. Built from `unit-of-work.md` (U5 scope), `domain-design/components.md` (ExternalInfo component), `contract-design/contract-summary.md` (C8), and `requirements-analysis/requirements.md` (FR5, US5). Stories covered: US5.1 to US5.4. `entities.md` holds the section shapes; `rules.md` holds BR5.1 to BR5.7. U5 has no database entities and no persistent storage.

## Scope

U5 provides three independent online-source adapters for Planning (contract C8):

- Weather: current and forecast weather from OpenWeatherMap (FR5.1)
- Hotels: search by city and minimum rating through Booking.com (FR5.2)
- Attractions: nearby attractions from Google Places (FR5.3)

Each adapter has its own timeout and failure result, so one failing source does not stop the others (US5.4). Results are returned to Planning as `Section` objects (data or unavailable with a reason) and are not stored (BR5.6).

Not in U5: plan assembly, conversation storage, document retrieval (those belong to U3 and U4). Booking, reservation, or payment is out of scope (requirements constraints).

## In-process interface (contract C8)

```yaml
interface: OnlineInfo                    # C8, owned by u5-external-info
provider: u5-external-info
consumers: [u3-planning]
operations:
  - name: weatherFor
    input: { destination: string, startDate: date, endDate: date }
    returns: WeatherSection
    note: current weather plus one forecast entry per date in the travel window
  - name: hotelsFor
    input: { city: string, minimumRating: integer 1..5 }
    returns: HotelSection
    note: only hotels at or above the rating; unavailable with reason if none found
  - name: attractionsNear
    input: { destination: string }
    returns: AttractionSection
    note: each source failure is a Section with unavailable=true, never an exception to the caller (US5.4)
```

## Flows

### Weather (US5.1)

1. Planning calls `weatherFor(destination, startDate, endDate)`.
2. The OpenWeatherMap adapter fetches current weather and a forecast entry for each date in the travel window.
3. If the call succeeds: return a WeatherSection with `unavailable=false`, `current`, and `forecast`.
4. If the call fails (timeout, 429, 5xx, unusable data): return a WeatherSection with `unavailable=true` and a `reason`.

### Hotels (US5.2)

1. Planning calls `hotelsFor(city, minimumRating)`.
2. The Booking.com adapter fetches hotels for the city, filtered to those at or above `minimumRating`.
3. If hotels are found: return a HotelSection with `unavailable=false` and the hotel list.
4. If no hotels meet the rating: return a HotelSection with `unavailable=true` and reason "none found at this rating" (AC5.2.2).
5. If the call fails: return a HotelSection with `unavailable=true` and the failure reason.

### Attractions (US5.3)

1. Planning calls `attractionsNear(destination)`.
2. The Google Places adapter fetches attractions near the destination.
3. If attractions are found: return an AttractionSection with `unavailable=false` and the attraction list.
4. If the call fails: return an AttractionSection with `unavailable=true` and the failure reason.

### Combined result for a plan

Planning calls all three adapters independently (BR5.4, BR5.5). The combined `OnlineInfoResult` contains all three sections, each either with data or marked unavailable. A single source failure does not prevent the plan from being returned (US5.4, AC5.4.1 to AC5.4.4).

## Errors

| Case | Response |
|---|---|
| OpenWeatherMap call fails | WeatherSection with unavailable=true and reason |
| Booking.com call fails | HotelSection with unavailable=true and reason |
| No hotels at the rating | HotelSection with unavailable=true, reason "none found at this rating" |
| Google Places call fails | AttractionSection with unavailable=true and reason |
| Adapter timeout | Treated as source failure; section marked unavailable |

No HTTP errors are returned by U5 directly — all results flow through contract C8 to U3, which assembles the plan. U3 sets HTTP statuses when it calls the embedding/client.
