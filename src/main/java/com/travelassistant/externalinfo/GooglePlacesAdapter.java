package com.travelassistant.externalinfo;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The Google Places adapter for attractions (FR5.3, US5.3), on the Places API (New). It locates the
 * destination with Text Search ({@code POST places:searchText}, field mask {@code
 * places.location}), then lists tourist attractions around that point with Nearby Search ({@code
 * POST places:searchNearby}, field mask {@code places.displayName,places.formattedAddress}). The
 * key is a header, and the field masks name only the fields the plan shows, which keeps the call on
 * the Pro SKU (see code-summary.md).
 */
final class GooglePlacesAdapter implements AttractionSource {

  /** The name shown to travellers and in the log. */
  static final String LABEL = "Google Places";

  private static final String KEY_HEADER = "X-Goog-Api-Key";
  private static final String MASK_HEADER = "X-Goog-FieldMask";
  private static final String LOCATE_MASK = "places.location";
  private static final String NEARBY_MASK = "places.displayName,places.formattedAddress";
  private static final String ATTRACTION_TYPE = "tourist_attraction";

  private final String baseUrl;
  private final String apiKey;
  private final Duration timeout;
  private final int radiusMetres;
  private final int maxResults;
  private final JsonMapper mapper;
  private final ExternalHttpTransport transport;

  /**
   * Creates the adapter from validated settings.
   *
   * @param baseUrl the absolute base URL, for example {@code https://places.googleapis.com/v1}
   * @param apiKey the API key
   * @param timeout the time allowed for each call
   * @param radiusMetres the search radius around the destination, from 1 to 50,000
   * @param maxResults the most attractions returned, from 1 to 20
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   */
  GooglePlacesAdapter(
      String baseUrl,
      String apiKey,
      Duration timeout,
      int radiusMetres,
      int maxResults,
      JsonMapper mapper,
      ExternalHttpTransport transport) {
    this.baseUrl = stripTrailingSlashes(baseUrl);
    this.apiKey = apiKey;
    this.timeout = timeout;
    this.radiusMetres = radiusMetres;
    this.maxResults = maxResults;
    this.mapper = mapper;
    this.transport = transport;
  }

  @Override
  public List<Attraction> nearby(String destination) {
    Place place = locate(destination);
    ObjectNode body = mapper.createObjectNode();
    body.putArray("includedTypes").add(ATTRACTION_TYPE);
    body.put("maxResultCount", maxResults);
    ObjectNode circle = body.putObject("locationRestriction").putObject("circle");
    circle
        .putObject("center")
        .put("latitude", place.latitude())
        .put("longitude", place.longitude());
    circle.put("radius", (double) radiusMetres);
    String reply =
        transport.post(
            LABEL,
            "nearby",
            URI.create(baseUrl + "/places:searchNearby"),
            headers(NEARBY_MASK),
            mapper.writeValueAsString(body),
            timeout);
    return toAttractions(ExternalReplies.parse(mapper, reply, LABEL));
  }

  private Place locate(String destination) {
    ObjectNode body = mapper.createObjectNode();
    body.put("textQuery", destination);
    body.put("pageSize", 1);
    String reply =
        transport.post(
            LABEL,
            "locate",
            URI.create(baseUrl + "/places:searchText"),
            headers(LOCATE_MASK),
            mapper.writeValueAsString(body),
            timeout);
    JsonNode places = ExternalReplies.parse(mapper, reply, LABEL).path("places");
    JsonNode location = places.path(0).path("location");
    if (!location.path("latitude").isNumber() || !location.path("longitude").isNumber()) {
      throw new ExternalInfoException(
          ExternalInfoErrorCode.NOT_LOCATED, LABEL + " could not find the destination.");
    }
    return new Place(location.path("latitude").asDouble(), location.path("longitude").asDouble());
  }

  /**
   * Reads the places of a Nearby Search reply. A reply with no places has no {@code places} key at
   * all, which is an empty result, not a failure.
   *
   * @param root the reply
   * @return the attractions with a name, in the provider's order
   */
  private static List<Attraction> toAttractions(JsonNode root) {
    JsonNode places = root.path("places");
    if (places.isMissingNode()) {
      return List.of();
    }
    if (!places.isArray()) {
      throw ExternalReplies.malformed(LABEL);
    }
    List<Attraction> attractions = new ArrayList<>(places.size());
    for (JsonNode place : places) {
      String name = place.path("displayName").path("text").asString("");
      if (!name.isBlank()) {
        attractions.add(new Attraction(name, place.path("formattedAddress").asString("")));
      }
    }
    return attractions;
  }

  private Map<String, String> headers(String fieldMask) {
    return Map.of(KEY_HEADER, apiKey, MASK_HEADER, fieldMask);
  }

  private static String stripTrailingSlashes(String url) {
    String trimmed = url;
    while (trimmed.endsWith("/")) {
      trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    return trimmed;
  }

  /** The location of the destination, from the Text Search reply. */
  private record Place(double latitude, double longitude) {}
}
