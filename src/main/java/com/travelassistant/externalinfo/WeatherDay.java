package com.travelassistant.externalinfo;

import java.time.LocalDate;

/**
 * One day of forecast, summarised from the provider's three-hour steps.
 *
 * @param date the day, in UTC as the provider reports it
 * @param minCelsius the lowest forecast temperature of the day, in degrees Celsius
 * @param maxCelsius the highest forecast temperature of the day, in degrees Celsius
 * @param description the provider's short description of the day's weather
 */
record WeatherDay(LocalDate date, double minCelsius, double maxCelsius, String description) {}
