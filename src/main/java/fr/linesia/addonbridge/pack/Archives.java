package fr.linesia.addonbridge.pack;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

public final class Archives {

    private static final Set<String> ARCHIVE_EXTENSIONS = Set.of("mcaddon", "mcpack", "mcworld", "zip");
    private static final Charset FALLBACK_CHARSET = Charset.forName("GBK");

    private Archives() {
    }

    public static boolean isArchive(Path path) {
        return Files.isRegularFile(path) && ARCHIVE_EXTENSIONS.contains(extension(path));
    }

    public static String extension(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static String baseName(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(0, dot);
    }

    public static String slug(String name) {
        String cleaned = name.replaceAll("[^A-Za-z0-9._-]+", "_").replaceAll("_+", "_");
        cleaned = cleaned.replaceAll("^[._]+", "").replaceAll("[._]+$", "");
        return cleaned.isEmpty() ? "pack" : cleaned;
    }

    public static String digest(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[1 << 16];
            try (InputStream in = Files.newInputStream(file)) {
                int read;
                while ((read = in.read(buffer)) > 0) {
                    digest.update(buffer, 0, read);
                }
            }
            return HexFormat.of().formatHex(digest.digest()).substring(0, 16);
        } catch (Exception e) {
            throw new IOException("cannot hash: " + file, e);
        }
    }

    public static void extract(Path archive, Path target) throws IOException {
        try {
            extractWith(archive, target, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException | java.util.zip.ZipException e) {
            extractWith(archive, target, FALLBACK_CHARSET);
        }
    }

    private static void extractWith(Path archive, Path target, Charset charset) throws IOException {
        deleteRecursively(target);
        Files.createDirectories(target);
        Path canonicalTarget = target.toRealPath();
        try (ZipFile zip = new ZipFile(archive.toFile(), charset)) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                Path resolved = canonicalTarget.resolve(entry.getName()).normalize();
                if (!resolved.startsWith(canonicalTarget)) {
                    continue;
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(resolved);
                    continue;
                }
                Files.createDirectories(resolved.getParent());
                try (InputStream in = zip.getInputStream(entry)) {
                    Files.copy(in, resolved, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    public static void zip(Path root, Path output) throws IOException {
        Files.createDirectories(output.getParent());
        Path temporary = output.resolveSibling(output.getFileName() + ".tmp");
        List<Path> files = listFiles(root);
        Collections.sort(files);
        try (OutputStream raw = Files.newOutputStream(temporary);
             ZipOutputStream zip = new ZipOutputStream(raw, StandardCharsets.UTF_8)) {
            for (Path file : files) {
                ZipEntry entry = new ZipEntry(root.relativize(file).toString().replace('\\', '/'));
                entry.setTime(0L);
                zip.putNextEntry(entry);
                Files.copy(file, zip);
                zip.closeEntry();
            }
        }
        Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING);
    }

    public static long fingerprint(Path root) throws IOException {
        List<Path> files = listFiles(root);
        Collections.sort(files);
        CRC32 crc = new CRC32();
        for (Path file : files) {
            crc.update(root.relativize(file).toString().getBytes(StandardCharsets.UTF_8));
            crc.update(Long.toString(Files.size(file)).getBytes(StandardCharsets.UTF_8));
        }
        return crc.getValue();
    }

    public static List<Path> listFiles(Path root) throws IOException {
        List<Path> files = new ArrayList<>();
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (attrs.isRegularFile()) {
                    files.add(file);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return files;
    }

    public static void deleteRecursively(Path path) throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        Files.walkFileTree(path, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.deleteIfExists(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                Files.deleteIfExists(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
