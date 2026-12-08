package com.whitecloud233.modid.herobrine_companion.client.service;

public enum ChatSurface {
    GAME,
    DESKTOP,
    EXTERNAL_PREVIEW,
    COMPANION_NOTICE,
    NARRATION;

    public boolean readOnly() { return this == DESKTOP || this == EXTERNAL_PREVIEW || this == COMPANION_NOTICE; }
    public boolean privateInput() { return this == EXTERNAL_PREVIEW; }
    public boolean persistent() { return this == GAME || this == DESKTOP; }
}
