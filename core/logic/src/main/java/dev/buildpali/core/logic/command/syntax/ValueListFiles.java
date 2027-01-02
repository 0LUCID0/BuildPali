package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.command.syntax.ClosestName;
import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The list files behind {@code name=list(names)}: {@code names.txt} in one folder of the server, a value on each line.
 *
 * <p>A name has no dot and no separator, so nothing outside the folder can be named. Files are read when used: an edited
 * file counts from the next command on. Empty lines are left out.</p>
 */
public final class ValueListFiles implements ValueTemplate.Lists {

    /** The largest file read. */
    static final long MAX_BYTES = 1 << 20;
    private static final String SUFFIX = ".txt";
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N}_-]{1,64}");

    private final Path folder;

    public ValueListFiles(Path folder) {
        this.folder = folder;
    }

    @Override
    public List<String> lines(String name) {
        Path file = NAME.matcher(name).matches() ? folder.resolve(name + SUFFIX) : null;
        // a link could lead out of the folder
        if (file == null || !Files.isRegularFile(file) || Files.isSymbolicLink(file)) throw missing(name);
        try {
            if (Files.size(file) > MAX_BYTES) {
                throw new InputException("msg.parse.template.list_too_large", "The list " + name + " is larger than 1 MB", "name", name);
            }
            String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            if (text.indexOf('\uFFFD') >= 0) throw new CharacterCodingException();
            List<String> lines = new ArrayList<>();
            for (String line : (text.startsWith("\uFEFF") ? text.substring(1) : text).split("\\R")) {
                if (!line.trim().isEmpty()) lines.add(line.trim());
            }
            return lines;
        } catch (CharacterCodingException e) {
            throw new InputException("msg.parse.template.list_not_text", "The list " + name + " is not UTF-8 text", "name", name);
        } catch (IOException e) {
            throw new InputException("msg.parse.template.list_unreadable", "The list " + name + " cannot be read: " + e.getMessage(),
                "name", name, "error", String.valueOf(e.getMessage()));
        }
    }

    /** The names of the lists there are, sorted. */
    public List<String> names() {
        if (!Files.isDirectory(folder)) return Collections.emptyList();
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(SUFFIX))
                .map(f -> f.substring(0, f.length() - SUFFIX.length())).filter(f -> NAME.matcher(f).matches())
                .sorted().collect(Collectors.toList());
        } catch (IOException e) {
            return Collections.emptyList();
        }
    }

    private InputException missing(String name) {
        String near = ClosestName.of(name, names());
        if (near != null) {
            return new InputException("msg.parse.template.no_list_near", "There is no list " + name + ": did you mean " + near + "?", "name", name, "near", near);
        }
        String file = folder.getFileName() + "/" + name + SUFFIX;
        return new InputException("msg.parse.template.no_list", "There is no list " + name + " (file " + file + ")", "name", name, "file", file);
    }
}
