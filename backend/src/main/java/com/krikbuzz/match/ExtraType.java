package com.krikbuzz.match;

public enum ExtraType {
    NONE(true),
    WIDE(false),
    NO_BALL(false),
    BYE(true),
    LEG_BYE(true);

    private final boolean legalDelivery;

    ExtraType(boolean legalDelivery) {
        this.legalDelivery = legalDelivery;
    }

    public boolean isLegalDelivery() {
        return legalDelivery;
    }
}
