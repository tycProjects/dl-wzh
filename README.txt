JM2K — ARM64 LIB TOOL SOURCE

Update: Clean vs Modded LIB Compare tab added.
- Select a clean/original .so and a modded .so separately.
- Compare runs as a streaming read-only scan (64 KiB buffers); it does not load both files fully into RAM.
- Reports file sizes, SHA-256 hashes, byte-identical status, differing byte count/length delta, and first differing offset.
- Saves a plain-text comparison report from the UI.
- Original and modded input files are never written or overwritten by comparison.

Existing LIB inspection and verified-byte patch-to-copy workflow remain separate. A byte difference is not proof of a specific mod feature, and this tool does not automatically convert differences into executable patches or inject code. A valid patch requires understanding the affected code/data, relocation/dependency requirements, exact target build, and testing in-game.

Target: Android app project, Java 17, minSdk 21, compileSdk 35.
