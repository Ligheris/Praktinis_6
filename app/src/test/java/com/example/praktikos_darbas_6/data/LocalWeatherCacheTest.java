package com.example.praktikos_darbas_6.data;

import android.content.SharedPreferences;

import com.example.praktikos_darbas_6.model.ForecastResponse;
import com.example.praktikos_darbas_6.model.Place;
import com.google.gson.Gson;

import org.junit.Before;
import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LocalWeatherCacheTest {

    private InMemorySharedPreferences prefs;
    private LocalWeatherCache cache;

    @Before
    public void setUp() {
        prefs = new InMemorySharedPreferences();
        cache = new LocalWeatherCache(prefs);
    }

    @Test
    public void loadPlaces_corruptedJson_returnsEmptyAndClearsKey() {
        prefs.edit().putString("places_json", "{not-valid-json").apply();

        List<Place> places = cache.loadPlaces();

        assertTrue(places.isEmpty());
        assertNull(prefs.getString("places_json", null));
    }

    @Test
    public void loadForecast_corruptedJson_returnsNullAndClearsKey() {
        prefs.edit().putString("forecast_vilnius", "[broken").apply();

        ForecastResponse response = cache.loadForecast("vilnius");

        assertNull(response);
        assertNull(prefs.getString("forecast_vilnius", null));
    }

    @Test
    public void saveAndLoadPlaces_roundTripSucceeds() {
        Place place = new Gson().fromJson(
                "{\"code\":\"vilnius\",\"name\":\"Vilnius\",\"administrativeDivision\":\"Vilniaus m. sav.\",\"countryCode\":\"LT\"}",
                Place.class
        );
        cache.savePlaces(Collections.singletonList(place));

        List<Place> loaded = cache.loadPlaces();

        assertEquals(1, loaded.size());
        assertEquals("vilnius", loaded.get(0).getCode());
        assertEquals("Vilnius", loaded.get(0).getName());
        assertTrue(cache.getPlacesUpdatedAt() > 0L);
    }

    @Test
    public void saveForecast_exceedingMaxLimit_evictsOldestEntry() {
        ForecastResponse sample = new Gson().fromJson(
                "{\"forecastType\":\"long-term\",\"forecastTimestamps\":[]}",
                ForecastResponse.class
        );

        int total = LocalWeatherCache.MAX_CACHED_FORECASTS + 3;
        for (int i = 0; i < total; i++) {
            cache.saveForecast("place_" + i, sample);
        }

        // Oldest 3 entries should be evicted
        assertNull(cache.loadForecast("place_0"));
        assertNull(cache.loadForecast("place_1"));
        assertNull(cache.loadForecast("place_2"));

        // Newer entries should remain
        assertNotNull(cache.loadForecast("place_3"));
        assertNotNull(cache.loadForecast("place_" + (total - 1)));
    }

    private static final class InMemorySharedPreferences implements SharedPreferences {
        private final Map<String, Object> data = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(data);
        }

        @Override
        public String getString(String key, String defValue) {
            Object v = data.get(key);
            return v instanceof String ? (String) v : defValue;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key, Set<String> defValues) {
            Object v = data.get(key);
            return v instanceof Set ? new HashSet<>((Set<String>) v) : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object v = data.get(key);
            return v instanceof Integer ? (Integer) v : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            Object v = data.get(key);
            return v instanceof Long ? (Long) v : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            Object v = data.get(key);
            return v instanceof Float ? (Float) v : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object v = data.get(key);
            return v instanceof Boolean ? (Boolean) v : defValue;
        }

        @Override
        public boolean contains(String key) {
            return data.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new InMemoryEditor(data);
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}

        private static final class InMemoryEditor implements Editor {
            private final Map<String, Object> target;
            private final Map<String, Object> pending = new HashMap<>();
            private final Set<String> removals = new HashSet<>();
            private boolean clearAll = false;

            InMemoryEditor(Map<String, Object> target) {
                this.target = target;
            }

            @Override
            public Editor putString(String key, String value) {
                pending.put(key, value);
                return this;
            }

            @Override
            public Editor putStringSet(String key, Set<String> values) {
                pending.put(key, values != null ? new HashSet<>(values) : null);
                return this;
            }

            @Override
            public Editor putInt(String key, int value) {
                pending.put(key, value);
                return this;
            }

            @Override
            public Editor putLong(String key, long value) {
                pending.put(key, value);
                return this;
            }

            @Override
            public Editor putFloat(String key, float value) {
                pending.put(key, value);
                return this;
            }

            @Override
            public Editor putBoolean(String key, boolean value) {
                pending.put(key, value);
                return this;
            }

            @Override
            public Editor remove(String key) {
                removals.add(key);
                pending.remove(key);
                return this;
            }

            @Override
            public Editor clear() {
                clearAll = true;
                pending.clear();
                removals.clear();
                return this;
            }

            @Override
            public boolean commit() {
                apply();
                return true;
            }

            @Override
            public void apply() {
                if (clearAll) {
                    target.clear();
                }
                for (String key : removals) {
                    target.remove(key);
                }
                for (Map.Entry<String, Object> entry : pending.entrySet()) {
                    if (entry.getValue() == null) {
                        target.remove(entry.getKey());
                    } else {
                        target.put(entry.getKey(), entry.getValue());
                    }
                }
            }
        }
    }
}
