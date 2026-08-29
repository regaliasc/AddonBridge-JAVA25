package fr.linesia.addonbridge.script;

import org.graalvm.polyglot.io.FileSystem;

import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessMode;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileAttribute;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class ModuleFileSystem implements FileSystem {

    private final Map<String, String> builtins = new HashMap<>();

    public ModuleFileSystem() {
        BuiltinModules.sources().forEach(builtins::put);
    }

    private String builtinFor(Path path) {
        String normalized = path.toString().replace('\\', '/');
        for (Map.Entry<String, String> entry : builtins.entrySet()) {
            String specifier = entry.getKey();
            if (normalized.equals(specifier)
                    || normalized.endsWith("/" + specifier)
                    || normalized.endsWith("/" + specifier + ".js")
                    || normalized.endsWith("/" + specifier + ".mjs")) {
                return entry.getValue();
            }
        }
        return null;
    }

    @Override
    public Path parsePath(URI uri) {
        return Paths.get(uri.getPath());
    }

    @Override
    public Path parsePath(String path) {
        return Paths.get(path);
    }

    @Override
    public void checkAccess(Path path, Set<? extends AccessMode> modes, LinkOption... options) throws IOException {
        if (builtinFor(path) != null) {
            return;
        }
        if (!Files.exists(path)) {
            throw new NoSuchFileException(path.toString());
        }
    }

    @Override
    public void createDirectory(Path dir, FileAttribute<?>... attrs) throws IOException {
        throw new IOException("read only");
    }

    @Override
    public void delete(Path path) throws IOException {
        throw new IOException("read only");
    }

    @Override
    public SeekableByteChannel newByteChannel(Path path, Set<? extends OpenOption> options,
                                              FileAttribute<?>... attrs) throws IOException {
        String builtin = builtinFor(path);
        if (builtin != null) {
            return new ReadOnlyChannel(builtin.getBytes(StandardCharsets.UTF_8));
        }
        return Files.newByteChannel(path, options, attrs);
    }

    @Override
    public DirectoryStream<Path> newDirectoryStream(Path dir, DirectoryStream.Filter<? super Path> filter)
            throws IOException {
        return Files.newDirectoryStream(dir, filter);
    }

    @Override
    public Path toAbsolutePath(Path path) {
        return path.isAbsolute() ? path : Paths.get("/").resolve(path);
    }

    @Override
    public Path toRealPath(Path path, LinkOption... options) throws IOException {
        if (builtinFor(path) != null) {
            return toAbsolutePath(path).normalize();
        }
        return path.toRealPath(options);
    }

    @Override
    public Map<String, Object> readAttributes(Path path, String attributes, LinkOption... options)
            throws IOException {
        if (builtinFor(path) != null) {
            return Map.of("isRegularFile", true, "isDirectory", false, "size", 1L);
        }
        return Files.readAttributes(path, attributes, options);
    }

    private static final class ReadOnlyChannel implements SeekableByteChannel {
        private final byte[] data;
        private int position;
        private boolean open = true;

        private ReadOnlyChannel(byte[] data) {
            this.data = data;
        }

        @Override
        public int read(ByteBuffer destination) {
            if (position >= data.length) {
                return -1;
            }
            int count = Math.min(destination.remaining(), data.length - position);
            destination.put(data, position, count);
            position += count;
            return count;
        }

        @Override
        public int write(ByteBuffer source) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long position() {
            return position;
        }

        @Override
        public SeekableByteChannel position(long newPosition) {
            position = (int) newPosition;
            return this;
        }

        @Override
        public long size() {
            return data.length;
        }

        @Override
        public SeekableByteChannel truncate(long size) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isOpen() {
            return open;
        }

        @Override
        public void close() {
            open = false;
        }
    }
}
