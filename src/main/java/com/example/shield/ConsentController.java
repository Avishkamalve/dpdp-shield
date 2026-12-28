package com.example.shield;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
public class ConsentController {
    private final JdbcTemplate db;

    public ConsentController(JdbcTemplate db) {
        this.db = db;
    }

    // Every change is a new row, so the history is kept
    @PostMapping("/consent")
    public String record(@RequestParam("userId") String userId,
                         @RequestParam("granted") boolean granted) {
        db.update("INSERT INTO consent_log (user_id, purpose, granted) VALUES (?, ?, ?)",
                userId, "ai_processing", granted);
        return granted ? "Consent recorded" : "Consent withdrawn";
    }

    @GetMapping("/consent")
    public List<Map<String, Object>> history(@RequestParam("userId") String userId) {
        return db.queryForList("SELECT * FROM consent_log WHERE user_id = ? ORDER BY id", userId);
    }
    @DeleteMapping("/users/{id}")
    public String erase(@PathVariable("id") String id) {
        int n = db.update("DELETE FROM consent_log WHERE user_id = ?", id);
        return "Erased " + n + " records";
    }
}