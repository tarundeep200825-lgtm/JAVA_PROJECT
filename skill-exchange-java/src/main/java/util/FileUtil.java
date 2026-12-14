package util;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Text / CSV file helpers. Every method closes its file with try-with-resources. */
public class FileUtil {

    /** Reads all non-blank lines of a text file. */
    public static List<String> readLines(String path) throws IOException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            while ((line = br.readLine()) != null) lines.add(line);
        }
        Iterator<String> it = lines.iterator();      // Iterator lets us remove while looping
        while (it.hasNext()) {
            if (it.next().trim().isEmpty()) it.remove();
        }
        return lines;
    }

    /** Writes (overwrites) a text file; creates the folder if needed. */
    public static void writeLines(String path, List<String> lines) throws IOException {
        makeParentFolder(path);
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(path))) {
            for (String l : lines) {
                bw.write(l);
                bw.newLine();
            }
        }
    }

    /** Adds one line at the end of a file (used by the activity log). */
    public static synchronized void appendLine(String path, String line) throws IOException {
        makeParentFolder(path);
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(path, true))) {
            bw.write(line);
            bw.newLine();
        }
    }

    /** Last n lines of a file (empty list if the file does not exist yet). */
    public static List<String> tail(String path, int n) throws IOException {
        if (!Files.exists(Paths.get(path))) return new ArrayList<>();
        List<String> all = readLines(path);
        return all.subList(Math.max(0, all.size() - n), all.size());
    }

    /** CSV cells cannot contain commas in our simple format, so replace them. */
    public static String cell(String s) { return s == null ? "" : s.replace(",", " "); }

    private static void makeParentFolder(String path) throws IOException {
        Path parent = Paths.get(path).toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
    }
}
