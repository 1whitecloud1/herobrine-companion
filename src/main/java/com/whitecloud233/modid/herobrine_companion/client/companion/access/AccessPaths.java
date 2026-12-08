package com.whitecloud233.modid.herobrine_companion.client.companion.access;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Locale;

public final class AccessPaths {
    private AccessPaths() { }

    public static Path directory(Path input) throws IOException {
        Path path = input.toAbsolutePath().normalize();
        if (path.getParent() == null || path.toString().startsWith("\\\\") || path.toString().startsWith("//"))
            throw new IOException("Choose a local subdirectory, not a volume or network root");
        verifyNoLinks(path);
        if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Directory does not exist");
        return path.toRealPath();
    }

    public static Path readable(Path input, List<Path> roots) throws IOException {
        Path path = input.toAbsolutePath().normalize();
        Path root = matchingRoot(path, roots);
        verifyNoLinks(path);
        Path actual = path.toRealPath();
        if (!actual.startsWith(root) || actual.equals(root)) throw new IOException("File is outside the allowed range");
        BasicFileAttributes attributes = Files.readAttributes(actual, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!attributes.isRegularFile()) throw new IOException("Only regular files can be read");
        String name = actual.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.contains(":") || name.startsWith(".") || name.contains("private") || name.contains("credential") || name.contains("secret")
                || name.contains("api_key") || name.contains("apikey") || name.equals("id_rsa") || name.endsWith(".pem"))
            throw new IOException("Sensitive file names are excluded");
        return actual;
    }

    public static Path outputDirectory(Path allowed) throws IOException {
        Path actual = directory(allowed);
        if (!actual.equals(allowed.toAbsolutePath().normalize())) throw new IOException("Output directory changed");
        return actual;
    }

    private static Path matchingRoot(Path path, List<Path> roots) throws IOException {
        for (Path approved : roots) {
            Path root = directory(approved);
            if (!root.equals(approved.toAbsolutePath().normalize())) continue;
            if (path.startsWith(root) && !path.equals(root)) return root;
        }
        throw new IOException("File is outside the allowed range");
    }

    public static void verifyNoLinks(Path path) throws IOException {
        Path absolute = path.toAbsolutePath().normalize();
        Path current = absolute.getRoot();
        for (Path part : absolute) {
            current = current.resolve(part);
            BasicFileAttributes attributes = Files.readAttributes(current, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (attributes.isSymbolicLink() || attributes.isOther()) throw new IOException("Links and reparse points are excluded");
            if (!current.toRealPath(LinkOption.NOFOLLOW_LINKS).equals(current.toRealPath()))
                throw new IOException("Redirected paths are excluded");
        }
    }
}
