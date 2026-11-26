package com.skillup.backend.model;

public enum ContractType {
    FULL_TIME, PART_TIME, CONTRACT, INTERNSHIP;

    public static ContractType fromInput(String v) {
        if (v == null || v.isBlank()) return null;
        try { return valueOf(v.trim().toUpperCase().replace('-', '_').replace(' ', '_')); } catch (IllegalArgumentException e) { return null; }
    }
}
