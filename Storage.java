package library.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Very small file store: one text file per table, one record per line, fields separated by '|'. */
public class Storage {
    private final Path dir;

    public Storage(Path dir) {
        this.dir = dir;
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public List<String[]> read(String file) {
        Path path = dir.resolve(file);
        List<String[]> rows = new ArrayList<>();
        if (!Files.exists(path)) return rows;
        try {
            for (String line : Files.readAllLines(path)) {
                if (!line.isBlank()) rows.add(line.split("\\|", -1));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return rows;
    }

    public void write(String file, List<String> lines) {
        try {
            Files.write(dir.resolve(file), lines);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
