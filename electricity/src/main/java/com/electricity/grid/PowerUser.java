package com.electricity.grid;

/** Entité de bloc prévenue quand son alimentation change. */
public interface PowerUser {
    void onPower(Node node);
}
