# WeirdChronicles R6 Fix Note

## Baseline & Verified R5 Evidence
- **Baseline**: `WeirdChronicles-1.20.1-Forge-Fixed-R5.zip` (`4EA12D3D29C9C223E29281E826CCB4CE6EC15CFBC2F9D6B93575179F1DB4DC81`).
- **Local Forge 47.2.20 / official mappings 1.20.1 / JDK 17 / Gradle 8.5 R5 result**:
  - `:compileJava`, `:processResources`, `:compileTestJava`, `:testClasses` all succeeded (0 compile errors).
  - `:test` ran 15 tests: **13 passed, 2 failed, 0 skipped** (exit code `1`).
  - Both failures were in `BossAltarBlockTest` (`ExceptionInInitializerError` -> `Not bootstrapped` triggered by `BossAltarBlock` inheriting `Block` / `FeatureElement.<clinit>`, followed by `NoClassDefFoundError` on the second test).

## R6 Surgical Fix (3 files)
1. **Added `src/main/java/com/weirdchronicles/block/BossAltarLogic.java`**:
   - Extracted the exact `ALTAR_CHART`, `RITUAL_TICKS` (60), `hasAltar`, `acceptsOffering`, `pickBossForAltar`, and `advanceRitualTicks` production logic into a pure-Java helper with zero Minecraft / Forge / `FeatureElement` imports.
2. **Updated `src/main/java/com/weirdchronicles/block/BossAltarBlock.java`**:
   - Production `use()` and `entityInside()` now call `BossAltarLogic` directly; static `pickBossForAltar` and `advanceRitualTicks` delegate to `BossAltarLogic`.
3. **Updated `src/test/java/com/weirdchronicles/block/BossAltarBlockTest.java`**:
   - Tests `BossAltarLogic.pickBossForAltar` and `BossAltarLogic.advanceRitualTicks` directly with all original assertions preserved and zero skipped tests.

## Verification Scope & Remaining Local Acceptance
- **Verified in sandbox (`ecj-3.38.0.jar` + `junit-platform-console-standalone-1.10.2.jar`)**:
  - `BossAltarLogic.java` + `BossAltarBlockTest.java` compiled cleanly with exit code `0` and executed **2/2 passed, 0 failed, 0 skipped** (exit code `0`).
  - All 94 Java files and 1643 JSON files passed static syntax/structure validation; `src/main/resources/` remains byte-identical to R5/R3.
- **Pending local Forge 47.2.20 verification**:
  - Full Gradle `:compileJava`, `:compileTestJava`, and `:test` (all 15 tests across 4 classes) must be re-run in the local Forge 47.2.20 / official mappings 1.20.1 / JDK 17 / Gradle 8.5 environment before claiming 15/15 pass.
