package com.example.praktikos_darbas_6.data;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.example.praktikos_darbas_6.model.ForecastResponse;
import com.example.praktikos_darbas_6.model.Place;
import com.google.firebase.auth.FirebaseAuth;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Asynchronous client for the Meteo.lt REST API.
 * Enforces that only authenticated Firebase users may issue network requests.
 */
public class MeteoApiClient {
    private static final String BASE_URL = "https://api.meteo.lt/v1";
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;

    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Gson gson = new Gson();

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(String message);
    }

    /**
     * Fetches all available places with coordinates from /v1/places.
     */
    public void fetchPlaces(Callback<List<Place>> callback) {
        if (!isUserAuthenticated()) {
            mainHandler.post(() -> callback.onError("Užklausą gali siųsti tik prisijungę vartotojai."));
            return;
        }

        executor.execute(() -> {
            try {
                String json = httpGet(BASE_URL + "/places");
                Type listType = new TypeToken<List<Place>>() {}.getType();
                List<Place> places = gson.fromJson(json, listType);
                if (places == null) {
                    mainHandler.post(() -> callback.onError("Tuščias serverio atsakymas."));
                    return;
                }
                mainHandler.post(() -> callback.onSuccess(places));
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Nepavyko gauti vietovių sąrašo";
                mainHandler.post(() -> callback.onError(msg));
            }
        });
    }

    /**
     * Fetches the long-term forecast for a specific place code.
     */
    public void fetchLongTermForecast(String placeCode, Callback<ForecastResponse> callback) {
        if (!isUserAuthenticated()) {
            mainHandler.post(() -> callback.onError("Užklausą gali siųsti tik prisijungę vartotojai."));
            return;
        }
        if (placeCode == null || placeCode.trim().isEmpty()) {
            mainHandler.post(() -> callback.onError("Nenurodytas vietovės kodas."));
            return;
        }

        String encodedCode = Uri.encode(placeCode.trim());
        executor.execute(() -> {
            try {
                String json = httpGet(BASE_URL + "/places/" + encodedCode + "/forecasts/long-term");
                ForecastResponse response = gson.fromJson(json, ForecastResponse.class);
                if (response == null) {
                    mainHandler.post(() -> callback.onError("Tuščias prognozės atsakymas."));
                    return;
                }
                mainHandler.post(() -> callback.onSuccess(response));
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Nepavyko gauti orų prognozės";
                mainHandler.post(() -> callback.onError(msg));
            }
        });
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    private boolean isUserAuthenticated() {
        try {
            return FirebaseAuth.getInstance().getCurrentUser() != null;
        } catch (IllegalStateException e) {
            return false;
        }
    }

    private String httpGet(String urlString) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlString).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setRequestProperty("Accept", "application/json");

        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP klaida: " + code);
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                return sb.toString();
            }
        } finally {
            connection.disconnect();
        }
    }
}
