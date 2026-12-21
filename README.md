# LHDiff Line Tracker (COMP-3110)

A Java tool that maps every line of an old version of a source file to its
location in a new version, following the LHDiff approach: preprocessing,
Unix diff (LCS) for unchanged lines, SimHash candidate lists, conflict
resolution with Levenshtein and cosine similarity, and line-split/merge
detection. It also uses that line tracking to find bug-fixing commits in a Git
repository and trace them back to the commits that introduced the bug
(Goal 3, see [GOAL3.md](GOAL3.md)).

## Requirements

- Java 17 or newer (JDK, so that `javac` is available). Check with `java -version`.
- No external libraries.
- Git on the `PATH`, only for the Goal 3 commands (`--analyze`, `--analyze-blame`, `--bonus`, `--bonus-test`).
- Python 3 only if you want to regenerate the XML mapping files.

## Build

Run from the repository root:

```bash
javac -encoding UTF-8 -d bin src/*.java
```

## Run

All commands are run from the repository root after building.

| What | Command |
|---|---|
| Map two files | `java -cp bin Main <old_file> <new_file>` |
| Run every test case in `dataset/` | `java -cp bin Main --test` |
| Run one test case | `java -cp bin Main --test dataset/case05_line_split` |
| Run the built-in regression tests | `java -cp bin Main --self-test` |
| Goal 3: find bug-fixing commits and trace them with LHDiff | `java -cp bin Main --analyze [repository_path]` |
| Goal 3: the same, traced with `git blame` (baseline) | `java -cp bin Main --analyze-blame [repository_path]` |
| Goal 3: trace one fixing commit | `java -cp bin Main --bonus <repository_path> <fix_commit> [max_depth]` |
| Goal 3: run the controlled Goal 3 tests | `java -cp bin Main --bonus-test` |

Example:

```bash
java -cp bin Main dataset/case01_simple/old.java dataset/case01_simple/new.java
```

Output is one mapping per line of the old file, for example `5-6` (old line 5
is new line 6), `4-4,5,6` (old line 4 was split into new lines 4, 5 and 6),
`5,6-5` (old lines 5 and 6 were merged into new line 5) or `6--1` (old line 6
was deleted).

`--test` prints PASS/FAIL per case, then strict and coverage pass rates and
link precision, recall and F1 over the whole dataset.

## Dataset

Every folder in `dataset/` is one file pair:

```
dataset/<case>/
    old.java       old version of the file
    new.java       new version of the file
    expected.txt   correct line mapping (format below)
    <case>.xml     the same mapping in XML format
```

- `case00` to `case20`: our own collected file pairs (folders `case11` to
  `case20` have short names). Each targets one kind of
  change: simple edits, comments, renaming, reordering, line split, line merge,
  wrapping, data structure change, function split, a mixture, method rename,
  code deletion, code insertion, brace style, if-to-switch, loop-to-stream,
  duplicate lines, move-and-edit, inline/extract variable, and constants plus
  Javadoc.
- `reiss_*`: file pairs from the Reiss benchmark, with their original XML.

### expected.txt format

```
N-M          old line N corresponds to new line M
N-M1,M2,M3   old line N was split into new lines M1, M2, M3
N1,N2-M      old lines N1, N2 were merged into new line M
```

Blank lines, deleted lines and added lines are not listed.

### XML format

The XML files follow the Reiss benchmark format. `VERSION 1` lists each
non-blank old line mapped to itself; `VERSION 2` gives its line in the new
file, `-1` if it was deleted. A line split across several new lines has one
`LOCATION` per new line.

```xml
<TEST NAME="case05_line_split" FILE="old.java">
 <VERSION NUMBER="1" CHECKED="TRUE">
   <LOCATION ORIG="4" NEW="4" />
 </VERSION>
 <VERSION NUMBER="2" CHECKED="TRUE">
   <LOCATION ORIG="4" NEW="4" />
   <LOCATION ORIG="4" NEW="5" />
   <LOCATION ORIG="4" NEW="6" />
 </VERSION>
</TEST>
```

To regenerate the XML after editing an `expected.txt`:

```bash
python3 scripts/expected_to_xml.py dataset/case*
```

## Source files

| File | Role |
|---|---|
| `src/Main.java` | Command-line entry point |
| `src/FileLoader.java`, `src/SourceLine.java` | Read files into numbered lines |
| `src/Preprocessor.java` | Step 1: normalize lines (whitespace, case) |
| `src/DiffAlgorithm.java` | Step 2: Unix diff / LCS for unchanged lines |
| `src/LHDiffMatcher.java` | Steps 3–5: SimHash candidates, conflict resolution, split/merge detection |
| `src/LineTracker.java` | Runs the full pipeline and adds deletion markers |
| `src/TestRunner.java` | Evaluates the tool against `dataset/` |
| `src/RegressionTests.java` | Small independent unit checks |
| `src/GitHistory.java` | Goal 3: reads commits and file versions from Git |
| `src/CommitAnalyzer.java` | Goal 3: traces a fixing commit back to bug-introducing candidates with LHDiff |
| `src/BlameCommitAnalyzer.java` | Goal 3: scans a repository for bug-fixing commits; LHDiff and `git blame` tracing |
| `src/BonusTests.java` | Goal 3: controlled tests with known bug origins |

## Progress

- [x] Setup and dataset integration
- [x] Step 1: Preprocessing
- [x] Step 2: Detect unchanged lines (Unix diff / LCS)
- [x] Reiss benchmark integration
- [x] Step 3: Generate candidate list (SimHash + Hamming)
- [x] Step 4: Resolve conflicts (Levenshtein + cosine)
- [x] Step 5: Detect line splits and merges
- [x] Own dataset: 21 file pairs with expected.txt and XML mappings
- [x] Project Goal 3: bug-fixing and bug-introducing commit analysis ([GOAL3.md](GOAL3.md))
