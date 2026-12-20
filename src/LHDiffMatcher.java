import java.util.*;
import java.util.regex.Pattern;

/** Steps 3–5 of LHDiff: candidate generation, conflict resolution and line splits. */
public final class LHDiffMatcher {
    private static final int K = 15;
    private static final int CONTEXT_RADIUS = 4;
    private static final double MATCH_THRESHOLD = 0.60;
    private static final double STRONG_THRESHOLD = 0.88;
    private static final double SPLIT_THRESHOLD = 0.80;
    private static final Pattern TOKEN = Pattern.compile("[\\p{L}\\p{N}_]+|[^\\s]");

    private static Map<String, Integer> tokens(String text) {
        Map<String, Integer> counts = new HashMap<>();
        var matcher = TOKEN.matcher(text);
        while (matcher.find()) counts.merge(matcher.group(), 1, Integer::sum);
        return counts;
    }

    // Split camelCase and SNAKE_CASE names, using the original case before normalization.
    private static Map<String, Integer> identifiers(String text) {
        String separated = text.replaceAll("([a-z0-9])([A-Z])", "$1 $2")
                .replace('_', ' ').toLowerCase(Locale.ROOT);
        Map<String, Integer> result = new HashMap<>();
        for (String token : separated.split("[^a-z0-9]+")) {
            if (token.length() > 2) result.merge(token, 1, Integer::sum);
        }
        return result;
    }

    private static long simHash(String text) {
        int[] weights = new int[64];
        for (var entry : tokens(text).entrySet()) {
            // FNV-1a followed by a bit-mixing finalizer to improve bit distribution.
            long hash = 0xcbf29ce484222325L;
            for (char c : entry.getKey().toCharArray()) {
                hash ^= c;
                hash *= 0x100000001b3L;
            }
            hash ^= hash >>> 33;
            hash *= 0xff51afd7ed558ccdL;
            hash ^= hash >>> 33;
            hash *= 0xc4ceb9fe1a85ec53L;
            hash ^= hash >>> 33;
            for (int i = 0; i < 64; i++) {
                weights[i] += ((hash >>> i & 1L) == 1 ? 1 : -1) * entry.getValue();
            }
        }
        long result = 0;
        for (int i = 0; i < 64; i++) if (weights[i] > 0) result |= 1L << i;
        return result;
    }

    // Character trigrams supplement whole tokens to tolerate identifier edits.
    private static String fingerprintText(String text) {
        String compact = text.replaceAll("[^a-z0-9]", "");
        StringBuilder result = new StringBuilder(text);
        for (int i = 0; i + 3 <= compact.length(); i++) {
            result.append(' ').append(compact, i, i + 3);
        }
        return result.toString();
    }

    private static String context(List<SourceLine> file, SourceLine line) {
        int index = line.getLineNumber() - 1;
        StringBuilder text = new StringBuilder();
        for (int i = Math.max(0, index - CONTEXT_RADIUS);
                i <= Math.min(file.size() - 1, index + CONTEXT_RADIUS); i++) {
            if (i != index) text.append(file.get(i).getNormalizedText()).append(' ');
        }
        return text.toString();
    }

    // Keep preceding and following context separate; closer neighbors count more.
    private static Map<String, Integer> directionalContext(
            List<SourceLine> file, SourceLine line, int direction) {
        Map<String, Integer> result = new HashMap<>();
        for (int distance = 1; distance <= CONTEXT_RADIUS; distance++) {
            int index = line.getLineNumber() - 1 + direction * distance;
            if (index < 0 || index >= file.size()) continue;
            for (var token : identifiers(file.get(index).getOriginalText()).entrySet()) {
                result.merge(token.getKey(), token.getValue() * (5 - distance), Integer::sum);
            }
        }
        return result;
    }

    static double levenshtein(String a, String b) {
        int max = Math.max(a.length(), b.length());
        if (max == 0) return 1.0;
        int[] prev = new int[b.length() + 1], curr = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(prev[j] + 1, curr[j - 1] + 1), prev[j - 1] + cost);
            }
            int[] temp = prev;
            prev = curr;
            curr = temp;
        }
        return 1.0 - (double) prev[b.length()] / max;
    }

    private static double cosine(Map<String, Integer> a, Map<String, Integer> b) {
        double dot = 0, x = 0, y = 0;
        for (var entry : a.entrySet()) {
            double value = entry.getValue();
            x += value * value;
            dot += value * b.getOrDefault(entry.getKey(), 0);
        }
        for (int value : b.values()) y += (double) value * value;
        return x == 0 || y == 0 ? 0 : dot / Math.sqrt(x * y);
    }

    private static class Feature {
        final SourceLine line;
        final long contentHash, contextHash;
        final Map<String, Integer> contextTokens, before, after, identifiers;

        Feature(SourceLine line, List<SourceLine> file) {
            this.line = line;
            String ctx = context(file, line);
            contentHash = simHash(fingerprintText(line.getNormalizedText()));
            contextHash = simHash(ctx);
            contextTokens = tokens(ctx);
            identifiers = LHDiffMatcher.identifiers(line.getOriginalText());
            before = directionalContext(file, line, -1);
            after = directionalContext(file, line, 1);
        }
    }

    private static class Pair {
        final Feature a, b;
        double score, edit, content, context;

        Pair(Feature a, Feature b, double score) {
            this.a = a;
            this.b = b;
            this.score = score;
        }

        void calculateSimilarity() {
            edit = levenshtein(a.line.getNormalizedText(), b.line.getNormalizedText());
            content = Math.max(edit, 0.4 * edit + 0.6 * cosine(a.identifiers, b.identifiers));
            String first = a.line.getNormalizedText().replaceAll("[{}\\s]", "");
            String second = b.line.getNormalizedText().replaceAll("[{}\\s]", "");
            int shorter = Math.min(first.length(), second.length());
            if (shorter >= 12 && (first.contains(second) || second.contains(first))) {
                content = Math.max(content, 0.85 + 0.15 * shorter / Math.max(first.length(), second.length()));
            }
            context = 0.5 * cosine(a.contextTokens, b.contextTokens)
                    + 0.25 * cosine(a.before, b.before)
                    + 0.25 * cosine(a.after, b.after);
        }

        void rank(NavigableMap<Integer, Integer> anchors) {
            double local = proximity(anchors, a.line, b.line);
            // Original 60:40 hybrid similarity, with a location adjustment.
            // This ranking score is not a probability and can exceed 1.
            score = 0.6 * content + 0.4 * context
                    + 0.17 * local - 0.17 * (1 - local) * (1 - content);
            if (content < 0.40 || (local < 0.15 && content < 0.80)
                    || a.line.getNormalizedText().startsWith("//") != b.line.getNormalizedText().startsWith("//")) score = 0;
        }
    }

    private static NavigableMap<Integer, Integer> anchors(
            List<String> exactMappings, List<SourceLine> oldLines) {
        NavigableMap<Integer, Integer> result = new TreeMap<>();
        for (String mapping : exactMappings) {
            String[] parts = mapping.split("-");
            int a = Integer.parseInt(parts[0]), b = Integer.parseInt(parts[1]);
            if (informative(oldLines.get(a - 1))) result.put(a, b);
        }
        return result;
    }

    private static boolean informative(SourceLine line) {
        return line.getNormalizedText().matches(".*[a-z0-9].*");
    }

    private static double proximity(NavigableMap<Integer, Integer> anchors, SourceLine a, SourceLine b) {
        int n = a.getLineNumber(), m = b.getLineNumber();
        var lo = anchors.floorEntry(n);
        var hi = anchors.ceilingEntry(n);
        if (lo == null && hi == null) return 0.5; // no positional evidence
        double predicted;
        if (lo == null) predicted = hi.getValue() + n - hi.getKey();
        else if (hi == null || lo.getKey().equals(hi.getKey())) {
            predicted = lo.getValue() + n - lo.getKey();
        } else {
            predicted = lo.getValue() + (double) (n - lo.getKey())
                    * (hi.getValue() - lo.getValue()) / (hi.getKey() - lo.getKey());
        }
        return 1.0 / (1 + Math.abs(m - predicted) / 3.0);
    }

    // Retained for callers of the original public interface.
    public static List<String> matchComplexLines(List<SourceLine> left, List<SourceLine> right,
            List<SourceLine> oldLines, List<SourceLine> newLines) {
        return matchComplexLines(left, right, oldLines, newLines,
                DiffAlgorithm.applyUnixDiff(oldLines, newLines).mappedLines);
    }

    public static List<String> matchComplexLines(List<SourceLine> leftList,
            List<SourceLine> rightList, List<SourceLine> oldLines, List<SourceLine> newLines,
            List<String> exactMappings) {
        var anchors = anchors(exactMappings, oldLines);
        List<Feature> left = new ArrayList<>(), right = new ArrayList<>();
        for (SourceLine line : leftList) if (!line.isBlank()) left.add(new Feature(line, oldLines));
        for (SourceLine line : rightList) if (!line.isBlank()) right.add(new Feature(line, newLines));

        // Step 3: shortlist at most K candidates per old line.
        // Hamming distance is the core score; proximity and identifier agreement
        // are additional heuristics for heavily edited lines.
        List<Pair> candidates = new ArrayList<>();
        for (Feature a : left) {
            List<Pair> ranked = new ArrayList<>();
            for (Feature b : right) {
                double distance = 0.6 * Long.bitCount(a.contentHash ^ b.contentHash)
                        + 0.4 * Long.bitCount(a.contextHash ^ b.contextHash)
                        - 18 * proximity(anchors, a.line, b.line)
                        - 12 * cosine(a.identifiers, b.identifiers);
                ranked.add(new Pair(a, b, distance));
            }
            ranked.sort(Comparator.comparingDouble(p -> p.score));
            candidates.addAll(ranked.subList(0, Math.min(K, ranked.size())));
        }

        // Step 4: match high-confidence pairs first, then re-rank with their
        // non-crossing location anchors. Reserve likely split/merge lines for Step 5.
        for (Pair p : candidates) p.calculateSimilarity();
        Set<Integer> usedOld = new HashSet<>(), usedNew = new HashSet<>();
        List<String> result = new ArrayList<>();
        List<String> reservedMerges = reserveRefactoredMerges(leftList, rightList, anchors, usedOld, usedNew);
        for (int pass = 0; pass < 2; pass++) {
            for (Pair p : candidates) p.rank(anchors);
            candidates.sort(Comparator.comparingDouble((Pair p) -> p.score).reversed());
            for (Pair p : candidates) {
                int a = p.a.line.getLineNumber(), b = p.b.line.getLineNumber();
                if (p.score <= (pass == 0 ? STRONG_THRESHOLD : MATCH_THRESHOLD)
                        || usedOld.contains(a) || usedNew.contains(b)) continue;
                if (bestGroup(p.a.line, rightList, usedNew, Math.max(SPLIT_THRESHOLD, p.edit)) != null
                        || bestGroup(p.b.line, leftList, usedOld, Math.max(SPLIT_THRESHOLD, p.edit)) != null) {
                    continue;
                }
                usedOld.add(a);
                usedNew.add(b);
                result.add(a + "-" + b);

                if (pass == 0 && p.edit > 0.70 && informative(p.a.line)) {
                    var lo = anchors.lowerEntry(a);
                    var hi = anchors.higherEntry(a);
                    if ((lo == null || lo.getValue() < b) && (hi == null || hi.getValue() > b)) {
                        anchors.put(a, b);
                    }
                }
            }
        }

        result.addAll(reservedMerges);
        // Step 5: detect consecutive line splits and the reverse operation, merges.
        detectSplits(leftList, rightList, usedOld, usedNew, result, false);
        detectSplits(rightList, leftList, usedNew, usedOld, result, true);
        return result;
    }

    // Reserve only strong two-to-one refactorings where both old lines provide
    // distinct content evidence. Allow one intervening deleted line.
    private static List<String> reserveRefactoredMerges(List<SourceLine> old, List<SourceLine> newer,
            NavigableMap<Integer,Integer> anchors, Set<Integer> usedOld, Set<Integer> usedNew) {
        record Merge(SourceLine a, SourceLine b, SourceLine target, double score) {}
        List<Merge> proposals = new ArrayList<>();
        Map<Integer,Boolean> hasLiteralMerge = new HashMap<>();
        for (int i=0;i<old.size();i++) {
            SourceLine a=old.get(i);
            if (a.isBlank()) continue;
            var at=identifiers(a.getOriginalText());
            if (at.isEmpty()) continue;
            for(int j=i+1;j<old.size();j++) {
                SourceLine b=old.get(j);
                if(b.getLineNumber()-a.getLineNumber()>2) break;
                if(b.isBlank()) continue;
                var bt=identifiers(b.getOriginalText());
                if(bt.isEmpty()) continue;
                var union=new HashMap<>(at);
                bt.forEach((k,v)->union.merge(k,v,Integer::sum));
                for(SourceLine target:newer) {
                    if(target.isBlank() || Math.max(proximity(anchors,a,target),proximity(anchors,b,target))<.45) continue;
                    var tt=identifiers(target.getOriginalText());
                    if(tt.size()<2) continue;
                    long uniqueA=at.keySet().stream().filter(k->tt.containsKey(k)&&!bt.containsKey(k)).count();
                    long uniqueB=bt.keySet().stream().filter(k->tt.containsKey(k)&&!at.containsKey(k)).count();
                    if(uniqueA==0 || uniqueB==0) continue;
                    double joint=cosine(union,tt), separate=Math.max(cosine(at,tt),cosine(bt,tt));
                    String joined=(a.getNormalizedText()+" "+b.getNormalizedText()).replaceAll("[{}\\s]","");
                    String dest=target.getNormalizedText().replaceAll("[{}\\s]","");
                    double edit=levenshtein(joined,dest);
                    if(edit>=.98 || (uniqueA>=2 && uniqueB>=2 && joint>=.80 && joint>separate+.12)) {
                        if(edit<.98 && hasLiteralMerge.computeIfAbsent(target.getLineNumber(),
                                key -> bestGroup(target,old,Set.of(),SPLIT_THRESHOLD)!=null)) continue;
                        proposals.add(new Merge(a,b,target,Math.max(edit,joint)));
                    }
                }
            }
        }
        proposals.sort(Comparator.comparingDouble(Merge::score).reversed());
        List<String> result=new ArrayList<>();
        for(Merge m:proposals) {
            int a=m.a().getLineNumber(),b=m.b().getLineNumber(),n=m.target().getLineNumber();
            if(usedOld.contains(a)||usedOld.contains(b)||usedNew.contains(n)) continue;
            usedOld.add(a);usedOld.add(b);usedNew.add(n);
            result.add(a+","+b+"-"+n);
        }
        return result;
    }

    // Shared search for split deferral and final split/merge detection.
    private static List<Integer> bestGroup(SourceLine single, List<SourceLine> parts,
            Set<Integer> usedParts, double minimum) {
        List<Integer> best = null;
        double bestScore = minimum;
        String text = single.getNormalizedText();
        for (int i = 0; i < parts.size(); i++) {
            SourceLine first = parts.get(i);
            if (first.isBlank() || usedParts.contains(first.getLineNumber())) continue;
            String joined = first.getNormalizedText();
            double previous = levenshtein(text, joined);
            List<Integer> ids = new ArrayList<>();
            ids.add(first.getLineNumber());
            for (int j = i + 1; j < parts.size(); j++) {
                SourceLine next = parts.get(j);
                if (next.isBlank() || usedParts.contains(next.getLineNumber())
                        || next.getLineNumber() != parts.get(j - 1).getLineNumber() + 1) break;
                joined += " " + next.getNormalizedText();
                double score = levenshtein(text, joined);
                if (score < previous) break;
                ids.add(next.getLineNumber());
                previous = score;
                if (score > bestScore) {
                    bestScore = score;
                    best = new ArrayList<>(ids);
                }
            }
        }
        return best;
    }

    private static void detectSplits(List<SourceLine> singles, List<SourceLine> parts,
            Set<Integer> usedSingle, Set<Integer> usedParts, List<String> result, boolean reverse) {
        for (SourceLine single : singles) {
            int id = single.getLineNumber();
            if (single.isBlank() || usedSingle.contains(id)) continue;
            List<Integer> best = bestGroup(single, parts, usedParts, SPLIT_THRESHOLD);
            if (best == null) continue;
            usedSingle.add(id);
            usedParts.addAll(best);
            StringJoiner joined = new StringJoiner(",");
            for (int part : best) joined.add(String.valueOf(part));
            result.add(reverse ? joined + "-" + id : id + "-" + joined);
        }
    }
}
