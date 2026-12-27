package com.travelassistant.externalinfo;

/**
 * One hotel from a provider.
 *
 * @param name the hotel's name
 * @param rating the star rating from 1 to 5, or null when the provider gives none; an unrated hotel
 *     never meets a minimum rating
 */
record HotelOffer(String name, Double rating) {}
