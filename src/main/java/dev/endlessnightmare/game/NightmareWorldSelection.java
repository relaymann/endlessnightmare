package dev.endlessnightmare.game;

public final class NightmareWorldSelection {
    private static volatile boolean selected;

    private NightmareWorldSelection() {
    }

    public static boolean isSelected() {
        return selected;
    }

    public static boolean toggle() {
        selected = !selected;
        return selected;
    }

    public static boolean consumeSelection() {
        boolean value = selected;
        selected = false;
        return value;
    }
}