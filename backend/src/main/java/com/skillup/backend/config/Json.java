package com.skillup.backend.config;

import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/** Lecture / écriture des colonnes JSON (stockées en LONGTEXT). */
@Component
public class Json {

    private final ObjectMapper mapper;

    public Json(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public String write(Object value) {
        if (value == null) return null;
        return mapper.writeValueAsString(value);
    }

    public Map<String, Object> readMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return mapper.readValue(json, new TypeReference<Map<String, Object>>() { });
        } catch (RuntimeException ex) {
            return Map.of();
        }
    }

    public List<Object> readList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return mapper.readValue(json, new TypeReference<List<Object>>() { });
        } catch (RuntimeException ex) {
            return List.of();
        }
    }

    public List<String> readStrings(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return mapper.readValue(json, new TypeReference<List<String>>() { });
        } catch (RuntimeException ex) {
            return List.of();
        }
    }
}
