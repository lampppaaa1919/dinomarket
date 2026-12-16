package com.dinomarket.model;

/** Стапки на ДДВ во Македонија. */
public enum VatRate {
    STANDARD(18),
    REDUCED(10),
    PREFERENTIAL(5);

    private final int percent;

    VatRate(int percent) {
        this.percent = percent;
    }

    public int getPercent() {
        return percent;
    }
}
