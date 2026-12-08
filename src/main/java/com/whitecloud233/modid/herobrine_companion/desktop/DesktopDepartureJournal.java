package com.whitecloud233.modid.herobrine_companion.desktop;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

final class DesktopDepartureJournal {
    private DesktopDepartureJournal() { }

    static void write(Path destination, CompoundTag data) throws IOException {
        Path file = destination.toAbsolutePath();
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "desktop-departure-", ".tmp");
        try {
            CompoundTag document = new CompoundTag();
            document.put("data", data);
            NbtUtils.addCurrentDataVersion(document);
            try (var output = Files.newOutputStream(temporary)) { NbtIo.writeCompressed(document, output); }
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) { channel.force(true); }
            try { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException unsupported) { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }
}
