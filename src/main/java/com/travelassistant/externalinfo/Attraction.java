package com.travelassistant.externalinfo;

/**
 * One attraction from a provider.
 *
 * @param name the attraction's name
 * @param address the formatted address, or empty when the provider gives none
 */
record Attraction(String name, String address) {}
