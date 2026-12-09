package com.example.praktikos_darbas_6.model;

import java.util.List;

/**
 * Response model for Meteo.lt /v1/places/{placeCode}/forecasts/long-term.
 */
public class ForecastResponse {
    private Place place;
    private String forecastType;
    private String forecastCreationTimeUtc;
    private List<ForecastTimestamp> forecastTimestamps;

    public Place getPlace() {
        return place;
    }

    public String getForecastType() {
        return forecastType;
    }

    public String getForecastCreationTimeUtc() {
        return forecastCreationTimeUtc;
    }

    public List<ForecastTimestamp> getForecastTimestamps() {
        return forecastTimestamps;
    }

    /**
     * Single hourly/3-hourly forecast entry.
     */
    public static class ForecastTimestamp {
        private String forecastTimeUtc;
        private double airTemperature;
        private double feelsLikeTemperature;
        private double windSpeed;
        private double windGust;
        private int relativeHumidity;
        private String conditionCode;

        public String getForecastTimeUtc() {
            return forecastTimeUtc;
        }

        public double getAirTemperature() {
            return airTemperature;
        }

        public double getFeelsLikeTemperature() {
            return feelsLikeTemperature;
        }

        public double getWindSpeed() {
            return windSpeed;
        }

        public double getWindGust() {
            return windGust;
        }

        public int getRelativeHumidity() {
            return relativeHumidity;
        }

        public String getConditionCode() {
            return conditionCode;
        }
    }
}
