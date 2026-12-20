package dev.nothingthrew.case21_json;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PreferencesController {

    // For PUT: the whole state, with primitive fields.
    record PreferencesRequest(boolean emailEnabled, int dailyLimit) {
    }

    // For PATCH: only what the client sends is changed, so every field can be absent.
    record PreferencesPatch(Boolean emailEnabled, Integer dailyLimit) {
    }

    private final PreferencesRepository preferences;

    PreferencesController(PreferencesRepository preferences) {
        this.preferences = preferences;
    }

    @PutMapping("/case21/preferences/{id}")
    @Transactional
    public PreferencesRequest replace(@PathVariable long id, @RequestBody PreferencesRequest request) {
        Preferences stored = preferences
                .findById(id)
                .orElseThrow();
        stored.change(request.emailEnabled(), request.dailyLimit());
        return new PreferencesRequest(stored.isEmailEnabled(), stored.getDailyLimit());
    }

    @PatchMapping("/case21/preferences/{id}")
    @Transactional
    public PreferencesRequest change(@PathVariable long id, @RequestBody PreferencesPatch patch) {
        Preferences stored = preferences
                .findById(id)
                .orElseThrow();
        boolean emailEnabled = patch.emailEnabled() != null ? patch.emailEnabled() : stored.isEmailEnabled();
        int dailyLimit = patch.dailyLimit() != null ? patch.dailyLimit() : stored.getDailyLimit();
        stored.change(emailEnabled, dailyLimit);
        return new PreferencesRequest(stored.isEmailEnabled(), stored.getDailyLimit());
    }
}
