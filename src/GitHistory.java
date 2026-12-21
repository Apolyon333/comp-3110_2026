import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Read-only access to Git snapshots. No checkout, blame, or external Java dependency. */
final class GitHistory {
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private final Path repo;
    private final Map<String, Optional<String>> parents = new HashMap<>();
    private final Map<String, List<Change>> changes = new HashMap<>();

    record Change(String status, String oldPath, String newPath) {}

    GitHistory(Path repo) throws IOException {
        this.repo = repo.toAbsolutePath().normalize();
        run("rev-parse", "--git-dir");
    }

    // Used by the test fixture too. Arguments are passed without a shell.
    String run(String... args) throws IOException {
        return new String(runBytes(args), StandardCharsets.UTF_8);
    }

    private byte[] runBytes(String... args) throws IOException {
        List<String> command = new ArrayList<>(List.of("git", "-C", repo.toString(), "--no-pager"));
        Collections.addAll(command, args);
        Path stderr = Files.createTempFile("lhdiff-git-", ".log");
        Process process = null;
        try {
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.environment().put("GIT_OPTIONAL_LOCKS", "0");
            builder.environment().put("GIT_TERMINAL_PROMPT", "0");
            builder.redirectError(stderr.toFile());
            process = builder.start();
            process.getOutputStream().close();
            byte[] output;
            try (var stdout = process.getInputStream()) {
                output = stdout.readNBytes(MAX_BYTES + 1);
            }
            if (output.length > MAX_BYTES) throw new IOException("Git output exceeds 8 MiB");
            int code = process.waitFor();
            if (code != 0) {
                String detail = Files.readString(stderr, StandardCharsets.UTF_8).strip();
                throw new IOException("git " + args[0] + " failed: " + detail);
            }
            return output;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Git operation interrupted", e);
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
            Files.deleteIfExists(stderr);
        }
    }

    String resolve(String ref) throws IOException {
        String hash = run("rev-parse", "--verify", "--end-of-options", ref + "^{commit}").strip();
        if (!hash.matches("[0-9a-f]{40}|[0-9a-f]{64}")) throw new IOException("Invalid commit: " + ref);
        return hash;
    }

    String subject(String hash) throws IOException {
        return run("show", "-s", "--format=%s", hash).strip();
    }

    String firstParent(String hash) throws IOException {
        Optional<String> cached = parents.get(hash);
        if (cached != null) return cached.orElse(null);

        // Read the real parent header so shallow history is not mistaken for a true root.
        String result = null;
        for (String line : run("cat-file", "commit", hash).split("\n")) {
            if (line.isEmpty()) break;
            if (line.startsWith("parent ")) {
                result = line.substring(7);
                break;
            }
        }
        parents.put(hash, Optional.ofNullable(result));
        return result;
    }

    List<Change> diff(String parent, String current) throws IOException {
        String key = parent + ":" + current;
        List<Change> cached = changes.get(key);
        if (cached != null) return cached;
        String[] fields = run("diff", "--no-ext-diff", "--no-textconv", "--name-status", "-z", "--find-renames",
                "--diff-filter=AMDRT", parent, current, "--").split(String.valueOf((char) 0), -1);
        List<Change> result = new ArrayList<>();
        for (int i = 0; i < fields.length && !fields[i].isEmpty();) {
            String status = fields[i++];
            String path = fields[i++];
            switch (status.charAt(0)) {
                case 'A' -> result.add(new Change("A", null, path));
                case 'D' -> result.add(new Change("D", path, null));
                case 'R' -> result.add(new Change("R", path, fields[i++]));
                default -> result.add(new Change(status, path, path));
            }
        }
        result = List.copyOf(result);
        changes.put(key, result);
        return result;
    }

    List<SourceLine> read(String hash, String path) throws IOException {
        if (path == null) return List.of();
        byte[] bytes = runBytes("cat-file", "blob", hash + ":" + path);
        for (byte b : bytes) if (b == 0) throw new UnsupportedFileException("binary file");
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            throw new UnsupportedFileException("not valid UTF-8");
        }
        List<SourceLine> lines = new ArrayList<>();
        text.lines().forEach(line -> lines.add(new SourceLine(lines.size() + 1,
                line, Preprocessor.normalize(line))));
        if (lines.size() > 4000) throw new UnsupportedFileException("more than 4,000 lines");
        return lines;
    }

    static final class UnsupportedFileException extends IOException {
        private static final long serialVersionUID = 1L;
        UnsupportedFileException(String message) { super(message); }
    }
}
