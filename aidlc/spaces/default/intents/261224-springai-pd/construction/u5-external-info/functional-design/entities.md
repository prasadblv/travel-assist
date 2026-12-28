# Entities: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `unit-of-work.md` (U5 scope), `domain-design/components.md` (ExternalInfo component), and `requirements-analysis/requirements.md` (FR5, US5). Source of truth for what U5 reads or writes. U5 owns no persistent entities; all data comes from live third-party APIs and is not stored.

```yaml
entities:
  - name: WeatherSection
    owner: u5-external-info (in-process value, not stored)
    description: Current and forecast weather for the plan dates, from OpenWeatherMap.
    attributes:
      - name: destination
        type: text
        required: true
      - name: startDate
        type: date
        required: true
      - name: endDate
        type: date
        required: true
      - name: current
        type: object
        required: false
        note: current weather: temperature, conditions, humidity
      - name: forecast
        type: array
        required: false
        note: forecast entries for each date in the travel window
      - name: unavailable
        type: boolean
        required: true
        note: true when the OpenWeatherMap source failed
      - name: reason
        type: text
        required: false
        note: the failure reason when unavailable
    references: []
    constraints:
      - each date in the travel window has at most one forecast entry
  - name: HotelSection
    owner: u5-external-info (in-process value, not stored)
    description: Hotel options for a city and minimum rating, from Booking.com.
    attributes:
      - name: city
        type: text
        required: true
      - name: minimumRating
        type: integer
        required: true
        allowed_values: [1, 2, 3, 4, 5]
      - name: hotels
        type: array
        required: false
        note: each entry: name, rating, price, address, availability
      - name: unavailable
        type: boolean
        required: true
        note: true when the Booking.com source failed or none at the rating
      - name: reason
        type: text
        required: false
        note: the failure reason, or "none found at this rating"
    references: []
    constraints:
      - only hotels at or above minimumRating are included
  - name: AttractionSection
    owner: u5-external-info (in-process value, not stored)
    description: Nearby attractions for a destination, from Google Places.
    attributes:
      - name: destination
        type: text
        required: true
      - name: attractions
        type: array
        required: false
        note: each entry: name, type, rating, address, distance
      - name: unavailable
        type: boolean
        required: true
        note: true when the Google Places source failed
      - name: reason
        type: text
        required: false
        note: the failure reason when unavailable
    references: []
    constraints:
      - each attraction has a name and a type
  - name: OnlineInfoResult
    owner: u5-external-info (in-process value, not stored; contract C8 result shape)
    description: The combined result of all three online sources for one plan request.
    attributes:
      - name: weather
        type: WeatherSection
        required: true
      - name: hotels
        type: HotelSection
        required: true
      - name: attractions
        type: AttractionSection
        required: true
    references: []
    constraints:
      - one failed source does not prevent the others from returning data (US5.4)
```

## Human-readable summary

| Entity | Owner | Stored | Purpose |
|---|---|---|---|
| WeatherSection | U5 | No | Weather for plan dates from OpenWeatherMap |
| HotelSection | U5 | No | Hotels by city and minimum rating from Booking.com |
| AttractionSection | U5 | No | Nearby attractions from Google Places |
| OnlineInfoResult | U5 | No | Combined result of all three sources |

U5 owns no database tables. All data is fetched live per request and returned as `Section` objects (data or unavailable with a reason) to Planning via contract C8.
