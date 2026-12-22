package com.krikbuzz.auth;

import com.fasterxml.jackson.annotation.JsonValue;

public enum Role {
    FAN("fan"),
    ADMIN("admin");

    private final String wireValue;

    Role(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String getWireValue() {
        return wireValue;
    }

    public String getAuthority() {
        return "ROLE_" + name();
    }
}
