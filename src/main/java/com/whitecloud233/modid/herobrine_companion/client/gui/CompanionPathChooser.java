package com.whitecloud233.modid.herobrine_companion.client.gui;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

final class CompanionPathChooser {
    private CompanionPathChooser() { }

    static CompletableFuture<Path> choose(String title, boolean directory) {
        CompletableFuture<Path> result = new CompletableFuture<>();
        Thread worker = new Thread(() -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                String selected;
                if (directory) selected = TinyFileDialogs.tinyfd_selectFolderDialog(title, "");
                else {
                    PointerBuffer filters = stack.mallocPointer(6);
                    for (String pattern : new String[]{"*.txt", "*.md", "*.json", "*.log", "*.csv", "*.docx"}) filters.put(stack.UTF8(pattern));
                    filters.flip();
                    selected = TinyFileDialogs.tinyfd_openFileDialog(title, "", filters, "Supported text documents", false);
                }
                result.complete(selected == null ? null : Path.of(selected));
            } catch (Throwable error) { result.completeExceptionally(error); }
        }, "Herobrine companion path picker");
        worker.setDaemon(true);
        worker.start();
        return result;
    }
}
