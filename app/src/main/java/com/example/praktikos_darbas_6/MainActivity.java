package com.example.praktikos_darbas_6;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.praktikos_darbas_6.data.LocalWeatherCache;
import com.example.praktikos_darbas_6.data.MeteoApiClient;
import com.example.praktikos_darbas_6.model.ForecastResponse;
import com.example.praktikos_darbas_6.model.Place;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Displays Meteo.lt locations on an OpenStreetMap view with filtering and local caching.
 * Accessible only to authenticated Firebase users.
 */
public class MainActivity extends AppCompatActivity {

    private static final int MAX_UNFILTERED_MARKERS = 250;
    private static final GeoPoint LITHUANIA_CENTER = new GeoPoint(55.1694, 23.8813);
    private static final String OSM_USER_AGENT = "MeteoZemelapis/1.0 (Android; edu-project)";
    private static final String PREF_TILE_CACHE_RESET = "osm_tile_cache_reset_v1";

    private FirebaseAuth firebaseAuth;
    private MeteoApiClient apiClient;
    private LocalWeatherCache localCache;

    private MapView mapView;
    private TextView userEmailText;
    private TextView statusText;
    private ProgressBar mapProgress;
    private TextInputEditText searchInput;
    private Spinner municipalitySpinner;

    private MaterialCardView forecastCard;
    private TextView forecastTitle;
    private TextView forecastSubtitle;
    private TextView forecastBody;

    private final List<Place> allPlaces = new ArrayList<>();
    private final List<String> municipalityOptions = new ArrayList<>();
    private String selectedMunicipality;
    private String searchQuery = "";
    private long activeForecastRequestId = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        Configuration.getInstance().setUserAgentValue(OSM_USER_AGENT);
        Configuration.getInstance().load(getApplicationContext(), prefs);
        Configuration.getInstance().setUserAgentValue(OSM_USER_AGENT);
        clearBlockedTileCacheOnce(prefs);

        setContentView(R.layout.activity_main);

        if (FirebaseApp.getApps(this).isEmpty()) {
            redirectToAuth();
            return;
        }

        firebaseAuth = FirebaseAuth.getInstance();
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            redirectToAuth();
            return;
        }

        apiClient = new MeteoApiClient();
        localCache = new LocalWeatherCache(this);

        bindViews();
        userEmailText.setText(user.getEmail() != null ? user.getEmail() : "Prisijungęs vartotojas");
        setupMap();
        setupFilters();
        loadInitialData();
    }

    private void bindViews() {
        mapView = findViewById(R.id.mapView);
        userEmailText = findViewById(R.id.userEmailText);
        statusText = findViewById(R.id.statusText);
        mapProgress = findViewById(R.id.mapProgress);
        searchInput = findViewById(R.id.searchInput);
        municipalitySpinner = findViewById(R.id.municipalitySpinner);

        forecastCard = findViewById(R.id.forecastCard);
        forecastTitle = findViewById(R.id.forecastTitle);
        forecastSubtitle = findViewById(R.id.forecastSubtitle);
        forecastBody = findViewById(R.id.forecastBody);

        MaterialButton refreshButton = findViewById(R.id.refreshButton);
        MaterialButton logoutButton = findViewById(R.id.logoutButton);
        MaterialButton closeForecastButton = findViewById(R.id.closeForecastButton);

        refreshButton.setOnClickListener(v -> fetchPlacesFromApi());
        logoutButton.setOnClickListener(v -> {
            firebaseAuth.signOut();
            redirectToAuth();
        });
        closeForecastButton.setOnClickListener(v -> {
            activeForecastRequestId++;
            forecastCard.setVisibility(View.GONE);
        });
    }

    private void setupMap() {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(7.5);
        mapView.getController().setCenter(LITHUANIA_CENTER);
    }

    private void setupFilters() {
        selectedMunicipality = getString(R.string.all_municipalities);

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                applyFiltersAndRenderMarkers();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        municipalitySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < municipalityOptions.size()) {
                    selectedMunicipality = municipalityOptions.get(position);
                    applyFiltersAndRenderMarkers();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void loadInitialData() {
        List<Place> cached = localCache.loadPlaces();
        if (!cached.isEmpty()) {
            updatePlaces(cached, true);
        }
        fetchPlacesFromApi();
    }

    private void fetchPlacesFromApi() {
        mapProgress.setVisibility(View.VISIBLE);
        statusText.setText(R.string.loading_places);

        apiClient.fetchPlaces(new MeteoApiClient.Callback<>() {
            @Override
            public void onSuccess(List<Place> result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                mapProgress.setVisibility(View.GONE);
                if (result != null && !result.isEmpty()) {
                    localCache.savePlaces(result);
                    updatePlaces(result, false);
                } else {
                    statusText.setText("API negrąžino vietovių.");
                }
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                mapProgress.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                if (!allPlaces.isEmpty()) {
                    statusText.setText(getString(R.string.loaded_from_cache) + " (" + allPlaces.size() + ")");
                } else {
                    statusText.setText("Klaida: " + message);
                }
            }
        });
    }

    private void updatePlaces(List<Place> places, boolean fromCache) {
        allPlaces.clear();
        for (Place place : places) {
            if (place.getCoordinates() != null && "LT".equalsIgnoreCase(place.getCountryCode())) {
                allPlaces.add(place);
            }
        }

        Set<String> divisions = new LinkedHashSet<>();
        for (Place p : allPlaces) {
            if (p.getAdministrativeDivision() != null && !p.getAdministrativeDivision().isEmpty()) {
                divisions.add(p.getAdministrativeDivision());
            }
        }
        List<String> sortedDivisions = new ArrayList<>(divisions);
        Collections.sort(sortedDivisions);

        String previousSelection = selectedMunicipality;
        municipalityOptions.clear();
        municipalityOptions.add(getString(R.string.all_municipalities));
        municipalityOptions.addAll(sortedDivisions);

        int selectionIndex = previousSelection != null ? municipalityOptions.indexOf(previousSelection) : 0;
        if (selectionIndex < 0) {
            selectionIndex = 0;
        }
        selectedMunicipality = municipalityOptions.get(selectionIndex);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                municipalityOptions
        );
        municipalitySpinner.setAdapter(adapter);
        municipalitySpinner.setSelection(selectionIndex, false);

        applyFiltersAndRenderMarkers();
        if (fromCache) {
            statusText.setText(getString(R.string.loaded_from_cache) + " (" + allPlaces.size() + ")");
        }
    }

    private void applyFiltersAndRenderMarkers() {
        String allLabel = getString(R.string.all_municipalities);
        boolean isFiltered = !allLabel.equals(selectedMunicipality) || !searchQuery.isEmpty();

        List<Place> matched = new ArrayList<>();
        for (Place place : allPlaces) {
            boolean matchesDivision = allLabel.equals(selectedMunicipality)
                    || selectedMunicipality.equals(place.getAdministrativeDivision());
            boolean matchesQuery = searchQuery.isEmpty()
                    || (place.getName() != null && place.getName().toLowerCase(Locale.ROOT).contains(searchQuery));
            if (matchesDivision && matchesQuery) {
                matched.add(place);
            }
        }

        mapView.getOverlays().clear();
        int limit = isFiltered ? matched.size() : Math.min(matched.size(), MAX_UNFILTERED_MARKERS);
        for (int i = 0; i < limit; i++) {
            Place place = matched.get(i);
            Marker marker = new Marker(mapView);
            marker.setPosition(new GeoPoint(
                    place.getCoordinates().getLatitude(),
                    place.getCoordinates().getLongitude()
            ));
            marker.setTitle(place.getName());
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setOnMarkerClickListener((m, mv) -> {
                onPlaceSelected(place);
                return true;
            });
            mapView.getOverlays().add(marker);
        }
        mapView.invalidate();

        if (!isFiltered && matched.size() > MAX_UNFILTERED_MARKERS) {
            statusText.setText(String.format(
                    Locale.getDefault(),
                    "Rodoma %d iš %d vietovių (filtruokite pagal savivaldybę arba paiešką)",
                    limit,
                    matched.size()
            ));
        } else {
            statusText.setText(String.format(
                    Locale.getDefault(),
                    "Rasta vietovių: %d",
                    matched.size()
            ));
        }

        if (isFiltered && !matched.isEmpty()) {
            Place first = matched.get(0);
            mapView.getController().animateTo(new GeoPoint(
                    first.getCoordinates().getLatitude(),
                    first.getCoordinates().getLongitude()
            ));
        }
    }

    private void onPlaceSelected(Place place) {
        if (place == null || place.getCode() == null || place.getCode().trim().isEmpty()) {
            return;
        }
        final long requestId = ++activeForecastRequestId;
        forecastCard.setVisibility(View.VISIBLE);
        forecastTitle.setText(place.getName());
        forecastSubtitle.setText(String.format(
                Locale.US,
                "%s (%.4f, %.4f)",
                place.getAdministrativeDivision() != null ? place.getAdministrativeDivision() : "",
                place.getCoordinates().getLatitude(),
                place.getCoordinates().getLongitude()
        ));
        forecastBody.setText(R.string.loading_forecast);

        apiClient.fetchLongTermForecast(place.getCode(), new MeteoApiClient.Callback<>() {
            @Override
            public void onSuccess(ForecastResponse result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                localCache.saveForecast(place.getCode(), result);
                if (requestId != activeForecastRequestId) {
                    return;
                }
                displayForecast(result, false);
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed() || requestId != activeForecastRequestId) {
                    return;
                }
                ForecastResponse cached = localCache.loadForecast(place.getCode());
                if (cached != null) {
                    displayForecast(cached, true);
                } else {
                    forecastBody.setText("Nepavyko gauti prognozės: " + message);
                }
            }
        });
    }

    private void displayForecast(ForecastResponse forecast, boolean fromCache) {
        if (forecast == null || forecast.getForecastTimestamps() == null
                || forecast.getForecastTimestamps().isEmpty()) {
            forecastBody.setText("Prognozės duomenų nėra.");
            return;
        }

        ForecastResponse.ForecastTimestamp latest = forecast.getForecastTimestamps().get(0);
        String cacheTag = fromCache ? " (iš lokalios talpyklos)" : "";
        forecastBody.setText(String.format(
                Locale.getDefault(),
                "Laikas (UTC): %s%s\nTemperatūra: %.1f °C (jaučiama %.1f °C)\nVėjas: %.1f m/s (gūsiai %.1f m/s)\nDrėgmė: %d%%\nSąlygos: %s",
                latest.getForecastTimeUtc(),
                cacheTag,
                latest.getAirTemperature(),
                latest.getFeelsLikeTemperature(),
                latest.getWindSpeed(),
                latest.getWindGust(),
                latest.getRelativeHumidity(),
                translateCondition(latest.getConditionCode())
        ));
    }

    private String translateCondition(String code) {
        if (code == null) return "Nežinoma";
        switch (code) {
            case "clear": return "Giedra";
            case "partly-cloudy": return "Mažai debesuota";
            case "cloudy-with-sunny-intervals": return "Debesuota su pragiedruliais";
            case "cloudy": return "Debesuota";
            case "light-rain": return "Nedidelis lietus";
            case "rain": return "Lietus";
            case "heavy-rain": return "Smarkus lietus";
            case "thunder": return "Perkūnija";
            case "isolated-thunderstorms": return "Trumpas lietus su perkūnija";
            case "thunderstorms": return "Liūtis su perkūnija";
            case "sleet": return "Šlapdriba";
            case "light-snow": return "Nedidelis sniegas";
            case "snow": return "Sniegas";
            case "heavy-snow": return "Smarkus sniegas";
            case "fog": return "Rūkas";
            default: return code;
        }
    }

    private void redirectToAuth() {
        Intent intent = new Intent(this, AuthActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void clearBlockedTileCacheOnce(SharedPreferences prefs) {
        if (prefs.getBoolean(PREF_TILE_CACHE_RESET, false)) {
            return;
        }
        File cacheDir = Configuration.getInstance().getOsmdroidTileCache();
        if (cacheDir != null && cacheDir.exists()) {
            deleteRecursively(cacheDir);
        }
        prefs.edit().putBoolean(PREF_TILE_CACHE_RESET, true).apply();
    }

    private void deleteRecursively(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        file.delete();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) {
            mapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapView != null) {
            mapView.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mapView != null) {
            mapView.onDetach();
        }
        if (apiClient != null) {
            apiClient.shutdown();
        }
    }
}
