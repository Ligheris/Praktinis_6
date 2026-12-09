package com.example.praktikos_darbas_6.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.praktikos_darbas_6.model.ForecastResponse;
import com.example.praktikos_darbas_6.model.Place;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Persists fetched Meteo.lt places and recently viewed forecasts locally in SharedPreferences.
 */
public class LocalWeatherCache {
    private static final String PREFS_NAME = "meteo_local_cache";
    private static final String KEY_PLACES_JSON = "places_json";
    private static final String KEY_PLACES_UPDATED_AT = "places_updated_at";
    private static final String KEY_LAST_FORECAST_PREFIX = "forecast_";
    private static final String KEY_FORECAST_ORDER = "forecast_lru_order";
    static final int MAX_CACHED_FORECASTS = 20;

    private final SharedPreferences prefs;
    private final Gson gson;

    public LocalWeatherCache(Context context) {
        this(context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE));
    }

    LocalWeatherCache(SharedPreferences prefs) {
        this.prefs = prefs;
        this.gson = new Gson();
    }

    public void savePlaces(List<Place> places) {
        if (places == null) {
            return;
        }
        prefs.edit()
                .putString(KEY_PLACES_JSON, gson.toJson(places))
                .putLong(KEY_PLACES_UPDATED_AT, System.currentTimeMillis())
                .apply();
    }

    public List<Place> loadPlaces() {
        String json = prefs.getString(KEY_PLACES_JSON, null);
        if (json == null || json.isEmpty()) {
            return Collections.emptyList();
        }
        try {
            Type listType = new TypeToken<List<Place>>() {}.getType();
            List<Place> parsed = gson.fromJson(json, listType);
            return parsed != null ? parsed : Collections.emptyList();
        } catch (JsonParseException | IllegalStateException e) {
            prefs.edit().remove(KEY_PLACES_JSON).apply();
            return Collections.emptyList();
        }
    }

    public long getPlacesUpdatedAt() {
        return prefs.getLong(KEY_PLACES_UPDATED_AT, 0L);
    }

    public void saveForecast(String placeCode, ForecastResponse forecast) {
        if (placeCode == null || placeCode.isEmpty() || forecast == null) {
            return;
        }
        List<String> order = loadForecastOrder();
        order.remove(placeCode);
        order.add(placeCode);

        SharedPreferences.Editor editor = prefs.edit();
        while (order.size() > MAX_CACHED_FORECASTS) {
            String evicted = order.remove(0);
            editor.remove(KEY_LAST_FORECAST_PREFIX + evicted);
        }
        editor.putString(KEY_FORECAST_ORDER, gson.toJson(order));
        editor.putString(KEY_LAST_FORECAST_PREFIX + placeCode, gson.toJson(forecast));
        editor.apply();
    }

    public ForecastResponse loadForecast(String placeCode) {
        if (placeCode == null || placeCode.isEmpty()) {
            return null;
        }
        String json = prefs.getString(KEY_LAST_FORECAST_PREFIX + placeCode, null);
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return gson.fromJson(json, ForecastResponse.class);
        } catch (JsonParseException | IllegalStateException e) {
            prefs.edit().remove(KEY_LAST_FORECAST_PREFIX + placeCode).apply();
            return null;
        }
    }

    private List<String> loadForecastOrder() {
        String json = prefs.getString(KEY_FORECAST_ORDER, null);
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            Type listType = new TypeToken<List<String>>() {}.getType();
            List<String> parsed = gson.fromJson(json, listType);
            return parsed != null ? new ArrayList<>(parsed) : new ArrayList<>();
        } catch (JsonParseException | IllegalStateException e) {
            prefs.edit().remove(KEY_FORECAST_ORDER).apply();
            return new ArrayList<>();
        }
    }
}
