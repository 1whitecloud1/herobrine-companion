package com.whitecloud233.modid.herobrine_companion.client.service;

import java.io.IOException;
import java.nio.file.Path;

record ConversationStorageEvent(Kind kind, Path file, Path preservedFile, IOException failure) {
    enum Kind { REPAIRED, RESTORED_BACKUP, RESET_CORRUPT, LOAD_FAILED, SAVE_FAILED }
}
