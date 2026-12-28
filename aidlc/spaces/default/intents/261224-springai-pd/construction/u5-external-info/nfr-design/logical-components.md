# Logical Components: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `functional-spec` (adapters) and `components.md` (ExternalInfo component).

## Component: ExternalInfo (U5-owned)
Owns the three online-source adapters: weather (OpenWeatherMap), hotels (Booking.com), attractions (Google Places). Called by U3 through contract C8 (OnlineInfo interface).

## Interface: OnlineInfo (C8, owned by U5)
Operations: weatherFor(destination, startDate, endDate), hotelsFor(city, minimumRating), attractionsNear(destination). Each returns a Section (data or unavailable with reason).
