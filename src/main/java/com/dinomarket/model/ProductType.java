package com.dinomarket.model;

public enum ProductType {
    /** Физички производ: има залиха и бара достава. */
    PRODUCT("Производ"),
    /** Услуга: нема ограничена залиха и не бара достава. */
    SERVICE("Услуга");

    private final String label;

    ProductType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
