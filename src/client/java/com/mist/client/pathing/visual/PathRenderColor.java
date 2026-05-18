package com.mist.client.pathing.visual;

public enum PathRenderColor {
    WALK(0xFF2FE6D6),
    CURRENT(0xFFEAFBFF),
    DESTINATION(0xFF2B7FFF),
    JUMP(0xFF7D5CFF),
    DROP(0xFF21A8FF),
    WATER(0xFF136CFF),
    CLIMB(0xFF32F29C),
    OPENABLE(0xFFFFD166);

    private final int argb;

    PathRenderColor(int argb) {
        this.argb = argb;
    }

    public int argb() {
        return argb;
    }

    public float red() {
        return ((argb >> 16) & 0xFF) / 255.0F;
    }

    public float green() {
        return ((argb >> 8) & 0xFF) / 255.0F;
    }

    public float blue() {
        return (argb & 0xFF) / 255.0F;
    }

    public float alpha() {
        return ((argb >> 24) & 0xFF) / 255.0F;
    }
}
