package com.example.praktikos_darbas_6.model;

/**
 * Represents a location entry from the Meteo.lt /v1/places endpoint.
 */
public class Place {
    private String code;
    private String name;
    private String administrativeDivision;
    private String countryCode;
    private Coordinates coordinates;

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getAdministrativeDivision() {
        return administrativeDivision;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public Coordinates getCoordinates() {
        return coordinates;
    }
}
