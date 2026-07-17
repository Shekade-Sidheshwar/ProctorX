package com.proctorx.service;

import org.json.JSONObject;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class GoogleTokenVerifier {
    private static final String TOKEN_INFO_URL = "https://oauth2.googleapis.com/tokeninfo?id_token=";
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public GoogleProfile verify(String idToken) throws IOException, InterruptedException {
        String clientId = System.getenv("GOOGLE_CLIENT_ID");
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalStateException("GOOGLE_CLIENT_ID is not configured on the backend.");
        }
        if (idToken == null || idToken.isBlank()) {
            throw new IllegalArgumentException("Google credential is required.");
        }

        String encodedToken = URLEncoder.encode(idToken, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(TOKEN_INFO_URL + encodedToken))
                .timeout(Duration.ofSeconds(8))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalArgumentException("Unable to verify Google account.");
        }

        JSONObject payload = new JSONObject(response.body());
        String audience = payload.optString("aud", "");
        if (!clientId.equals(audience)) {
            throw new IllegalArgumentException("Google credential was not issued for this application.");
        }
        if (!"true".equalsIgnoreCase(payload.optString("email_verified", "false"))) {
            throw new IllegalArgumentException("Google email address is not verified.");
        }

        String email = payload.optString("email", "").trim();
        String name = payload.optString("name", "").trim();
        if (email.isBlank()) {
            throw new IllegalArgumentException("Google account did not provide an email address.");
        }
        if (name.isBlank()) {
            name = email.substring(0, email.indexOf('@') > 0 ? email.indexOf('@') : email.length());
        }
        return new GoogleProfile(name, email);
    }

    public record GoogleProfile(String name, String email) {
    }
}
