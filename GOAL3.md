# Goal 3: Bug-Fixing and Bug-Introducing Commit Analysis

**Contributor:** Varunteja Katakam

## Implementation

Goal 3 identifies potential bug-fixing commits by scanning Git commit history and analyzing commit-message keywords. Two approaches are implemented for tracing potential bug-introducing commits: Git blame and LHDiff-based line history tracking.

The original Git blame implementation is preserved as a baseline, while the automatic repository scanner is integrated with the shared LHDiff algorithm.

## Usage

Compile the project:

    javac -encoding UTF-8 src/*.java

Run LHDiff-based analysis:

    java -cp src Main --analyze [repository_path]

Run Git blame-based analysis:

    java -cp src Main --analyze-blame [repository_path]

Run automated tests:

    java -cp src Main --bonus-test
    java -cp src Main --self-test

## Results

Both approaches correctly identified the known introducing commits for multiplication, age validation and price calculation bugs.

| Evaluation | Result |
|---|---|
| Known modified-line bug origins | 3/3 |
| Automated bonus operational checks | 10/10 |
| Exact candidate sets | 6/8 |
| Bonus precision | 83.33% |
| Bonus recall | 83.33% |
| Bonus F1 score | 83.33% |
| Regression tests | 15/15 |

## Limitations

Commit-message classification and line-history analysis are heuristic methods. Insertion-only fixes may not provide previous source lines to trace, while unrelated changes can introduce false-positive candidates. Documentation-only commits are excluded from automatic LHDiff scanning, although mixed commits may still contain unrelated changes.

The controlled evaluation does not establish accuracy across all real-world repositories.

## Conclusion

The implementation provides automatic repository analysis, LHDiff-based bug-introduction tracing and a Git blame baseline for comparison.