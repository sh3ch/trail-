package com.example.sandevistan;

import net.fabricmc.api.ClientModInitializer;

public class SandevistanClient implements ClientModInitializer {
    public static final String MOD_ID = "sandevistan_trails";

    @Override
    public void onInitializeClient() {
        AfterimageManager.clear();
    }
}
