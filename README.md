# LHDiff Line Tracker

## execution

- two files: `java Main <old_file> <new_file>`
- every test: `java Main --test`
- specific test (folder): `java Main --test dataset/reiss_ArrayReference`

## Tareas (To-Do)

- [x] Setup and dataset integration
- [x] Step 1: Preprocessing 
- [x] Step 2: Detect Unchanged Lines (Unix diff / LCS)
- [x] Reiss Benchmark integration
- [ ] Step 3: Generate Candidate List (Simhash + Hamming)
- [ ] Step 4: Resolve Conflicts (Levenshtein + Cosine)
- [ ] Step 5: Detect Line Splits
- [ ] Project Goal 3: Bug-fix commit analyzer and more tests.
