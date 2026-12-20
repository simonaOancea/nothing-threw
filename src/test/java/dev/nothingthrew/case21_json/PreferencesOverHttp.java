package dev.nothingthrew.case21_json;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

// Shared by the three test classes of this case: one stored row (email on, limit 50) and real HTTP calls.
abstract class PreferencesOverHttp {

    @LocalServerPort
    int port;

    @Autowired
    PreferencesRepository preferences;

    @Autowired
    JdbcTemplate jdbc;

    long id;

    @BeforeEach
    void emailOnAndLimitFifty() {
        id = preferences
                .save(new Preferences(true, 50))
                .getId();
    }

    HttpResponse<String> put(String json) throws Exception {
        return send("PUT", json);
    }

    HttpResponse<String> patch(String json) throws Exception {
        return send("PATCH", json);
    }

    Map<String, Object> row() {
        return jdbc.queryForMap("select email_enabled, daily_limit from preferences where id = ?", id);
    }

    private HttpResponse<String> send(String method, String json) throws Exception {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + port + "/case21/preferences/" + id))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(json))
                .build();
        return HttpClient
                .newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());
    }
}
