#!/usr/bin/env python3
"""
WeirdChronicles 1.20.1 Forge R4 Comprehensive Static & Regression Verification Suite.
Strictly distinguishes:
  [STATIC / STRUCTURAL / SHA-256 REGRESSION] -> Executed in this environment
  [JAVAC / GRADLE / JUNIT 5 / FORGE RUNTIME] -> Requires local JDK 17 + Gradle + network
"""
import hashlib
import json
import os
import re
import subprocess
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
R3_ZIP = Path("/working_dir/c_21ea969abea0a864/artifacts/file_generation/ttl=63d/output/WeirdChronicles-1.20.1-Forge-Fixed-R3.zip")

EXPECTED_MODIFIED_R4 = {
    "build.gradle",
    "src/main/java/com/weirdchronicles/block/BlockEventHandler.java",
    "src/main/java/com/weirdchronicles/block/BossAltarBlock.java",
    "src/main/java/com/weirdchronicles/combat/ActiveItemAndProjectileService.java",
    "src/main/java/com/weirdchronicles/combat/CombatEventHandler.java",
    "src/main/java/com/weirdchronicles/combat/WorldGameplayEventHandler.java",
    "src/main/java/com/weirdchronicles/dimension/DemonSealTowerData.java",
    "src/main/java/com/weirdchronicles/dimension/DemonSealTowerService.java",
    "src/main/java/com/weirdchronicles/entity/EntityHealthService.java",
    "src/main/java/com/weirdchronicles/entity/EntityRankService.java",
    "src/main/java/com/weirdchronicles/entity/WeirdMonsterEntity.java",
    "src/main/java/com/weirdchronicles/entity/WeirdNpcEntity.java",
    "src/main/java/com/weirdchronicles/entity/WeirdProjectileEntity.java",
    "src/main/java/com/weirdchronicles/network/WeirdActionPacket.java",
}

def sha256_bytes(b: bytes) -> str:
    return hashlib.sha256(b).hexdigest().upper()

def check_java_syntax_sanity():
    errors = []
    java_files = sorted(list((ROOT / "src/main/java").rglob("*.java")) + list((ROOT / "src/test/java").rglob("*.java")))
    for jf in java_files:
        text = jf.read_text(encoding="utf-8")
        # Strip string literals & comments for brace/paren balance check
        cleaned = re.sub(r'//.*', '', text)
        cleaned = re.sub(r'/\*.*?\*/', '', cleaned, flags=re.S)
        cleaned = re.sub(r'"(?:\\.|[^"\\])*"', '""', cleaned)
        cleaned = re.sub(r"'(?:\\.|[^'\\])*'", "''", cleaned)
        if cleaned.count('{') != cleaned.count('}'):
            errors.append(f"Brace mismatch in {jf.relative_to(ROOT)}: {{={cleaned.count('{')} }}={cleaned.count('}')}")
        if cleaned.count('(') != cleaned.count(')'):
            errors.append(f"Paren mismatch in {jf.relative_to(ROOT)}: (={cleaned.count('(')} )={cleaned.count(')')}")
        if not re.search(r'^\s*package\s+com\.weirdchronicles', text, re.M):
            errors.append(f"Missing package declaration in {jf.relative_to(ROOT)}")
    return len(java_files), errors

def check_json_validity():
    errors = []
    json_files = sorted((ROOT / "src/main/resources").rglob("*.json"))
    for jf in json_files:
        try:
            json.loads(jf.read_text(encoding="utf-8"))
        except Exception as e:
            errors.append(f"Invalid JSON {jf.relative_to(ROOT)}: {e}")
    return len(json_files), errors

def check_r4_invariants():
    errors = []
    def rd(rel):
        return (ROOT / rel).read_text(encoding="utf-8")

    # 1. Floor 10 fz & WeirdMonsterEntity
    wm = rd("src/main/java/com/weirdchronicles/entity/WeirdMonsterEntity.java")
    for token in ["DATA_FZ_MODE", "EntityDimensions.fixed(0.6f, 2.0f)", "PushReaction.IGNORE", "WeirdFzMode", "isFzMode()", "!isFzMode() && this.ownerUUID == null"]:
        if token not in wm:
            errors.append(f"WeirdMonsterEntity missing expected token: {token}")

    # 2. DemonSealTowerService: Floor 10 fz, 4..11 digits, no HP fallback, fixed ranks 3-12, batch ID, resetTower, rollback
    dts = rd("src/main/java/com/weirdchronicles/dimension/DemonSealTowerService.java")
    for token in [
        "BAGUA_DIGITS = {4, 5, 6, 7, 8, 9, 10, 11}",
        "TAG_TOWER_BATCH_ID",
        "TAG_TOWER_COUNTED",
        "applyFixedTowerRank",
        "resetTower(",
        "rollbackSpawned(",
        "onTowerEntityJoin(",
        "evaluateFloor10Kill(",
        "isValidTowerKill(",
        'new SpawnSpec(31.5, 33.5, "boar_king", 1200, 1, 25, false)',
        'new SpawnSpec(31.5, 33.5, "red_tiger", 2300, 1, 25, false)',
        'new SpawnSpec(31.5, 33.5, "peach_fairy", 5000, 1, 25, false)',
        'new SpawnSpec(31.5, 33.5, "sworder", 8000, 1, 25, false)',
        'new SpawnSpec(31.5, 33.5, "a_song", 5000, 2, 35, false)',
        'new SpawnSpec(31.5, 33.5, "island_master", 10000, 2, 25, false)',
        'new SpawnSpec(31.5, 33.5, "evil_sworder", 15000, 2, 25, false)',
        'new SpawnSpec(31.5, 33.5, "chain_iron_man", 35000, 2, 25, false)',
        'new SpawnSpec(31.5, 33.5, "chain_iron_beast", 50000, 2, 25, false)',
    ]:
        if token not in dts:
            errors.append(f"DemonSealTowerService missing expected token: {token}")
    if "Math.round(event.getEntity().getMaxHealth())" in dts:
        errors.append("DemonSealTowerService still contains HP-guessing fallback!")

    # 3. EntityHealthService & CombatEventHandler: LivingDamageEvent LOWEST, no 0.001f / +100f hacks
    ehs = rd("src/main/java/com/weirdchronicles/entity/EntityHealthService.java")
    ceh = rd("src/main/java/com/weirdchronicles/combat/CombatEventHandler.java")
    if "LivingDamageEvent" not in ehs or "EventPriority.LOWEST" not in ehs:
        errors.append("EntityHealthService missing LivingDamageEvent LOWEST handler")
    ehs_code = re.sub(r"//.*", "", re.sub(r"/\*.*?\*/", "", ehs, flags=re.S))
    if "0.001f" in ehs_code or "+ 100.0f" in ehs_code:
        errors.append("EntityHealthService still contains 0.001f or +100.0f hack")
    if "applyVirtualDamage" in ceh:
        errors.append("CombatEventHandler still calls applyVirtualDamage in LivingHurtEvent")

    # 4. WeirdProjectileEntity: SynchedEntityData + exact 8 projectile trails matching projectile_config.json & WeirdParticleEffects
    wpe = rd("src/main/java/com/weirdchronicles/entity/WeirdProjectileEntity.java")
    wfx = rd("src/main/java/com/weirdchronicles/effect/WeirdParticleEffects.java")
    if "DATA_SOURCE_ITEM_ID" not in wpe or "EntityDataSerializers.STRING" not in wpe:
        errors.append("WeirdProjectileEntity missing SynchedEntityData DATA_SOURCE_ITEM_ID")
    proj_cfg = json.loads((ROOT / "src/main/resources/data/weird_chronicles/config/projectile_config.json").read_text(encoding="utf-8"))
    proj_items = sorted(k for k, v in proj_cfg.items() if isinstance(v, dict) and isinstance(v.get("projectile"), dict))
    instant_items = sorted(k for k, v in proj_cfg.items() if not (isinstance(v, dict) and isinstance(v.get("projectile"), dict)))
    if len(proj_items) != 8:
        errors.append(f"Expected 8 projectile items in projectile_config.json, found {len(proj_items)}")
    for pi in proj_items:
        part_id = f"{pi}_projectile"
        if f'case "{pi}" -> "{part_id}"' not in wpe:
            errors.append(f"WeirdProjectileEntity missing trail mapping for {pi} -> {part_id}")
        if f'"{part_id}"' not in wfx:
            errors.append(f"WeirdParticleEffects missing particle {part_id}")
    for bad in ["talisman_clear", "talisman_strengthen", "talisman_thunder", "talisman_weak", "talisman_soul_suppress_projectile"]:
        if bad in wpe:
            errors.append(f"WeirdProjectileEntity still references invalid/instant trail: {bad}")

    # 5. WorldGameplayEventHandler: FireworkRocketEntity + resetTower
    wgeh = rd("src/main/java/com/weirdchronicles/combat/WorldGameplayEventHandler.java")
    for token in ["FireworkRocketEntity", "event.loadedFromDisk()", "DemonSealTowerService.resetTower("]:
        if token not in wgeh:
            errors.append(f"WorldGameplayEventHandler missing expected token: {token}")

    # 6. Atomic material protection in BlockEventHandler, BossAltarBlock, ActiveItemAndProjectileService, WeirdNpcEntity
    beh = rd("src/main/java/com/weirdchronicles/block/BlockEventHandler.java")
    if "if (!sl.addFreshEntity(fox))" not in beh or "RemovalReason.DISCARDED" not in beh:
        errors.append("BlockEventHandler missing atomic rollback for 6-lantern array")
    bab = rd("src/main/java/com/weirdchronicles/block/BossAltarBlock.java")
    if "summonAllAtomic(" not in bab or "RemovalReason.DISCARDED" not in bab:
        errors.append("BossAltarBlock missing summonAllAtomic rollback")
    ais = rd("src/main/java/com/weirdchronicles/combat/ActiveItemAndProjectileService.java")
    if "if (!player.level().addFreshEntity(proj))" not in ais:
        errors.append("ActiveItemAndProjectileService missing addFreshEntity check before shrink")
    wne = rd("src/main/java/com/weirdchronicles/entity/WeirdNpcEntity.java")
    if "Pre-verify stage 3 reward item" not in wne or "Pre-verify reward item BEFORE" not in wne:
        errors.append("WeirdNpcEntity missing pre-verification before shrink")

    return errors

def check_r3_regression_sha256():
    if not R3_ZIP.exists():
        return {"skipped": True, "reason": f"R3 zip not found at {R3_ZIP}"}
    r3_hashes = {}
    with zipfile.ZipFile(R3_ZIP, 'r') as zf:
        for info in zf.infolist():
            if info.is_dir():
                continue
            parts = info.filename.split('/', 1)
            rel = parts[1] if len(parts) == 2 else parts[0]
            r3_hashes[rel] = sha256_bytes(zf.read(info.filename))

    unchanged = 0
    modified = []
    missing = []
    unexpected_modified = []
    for rel, h3 in sorted(r3_hashes.items()):
        p = ROOT / rel
        if not p.exists():
            missing.append(rel)
            continue
        h4 = sha256_bytes(p.read_bytes())
        if h4 == h3:
            unchanged += 1
        else:
            modified.append(rel)
            if rel not in EXPECTED_MODIFIED_R4 and not rel.startswith("docs/"):
                unexpected_modified.append(rel)
    return {
        "skipped": False,
        "r3_total_files": len(r3_hashes),
        "unchanged_exact_sha256": unchanged,
        "modified_files": modified,
        "missing_from_r4": missing,
        "unexpected_modified": unexpected_modified,
    }

def probe_env():
    results = {}
    for cmd in [["java", "-version"], ["javac", "-version"], ["gradle", "-version"]]:
        try:
            proc = subprocess.run(cmd, capture_output=True, text=True, timeout=10)
            out = (proc.stdout + proc.stderr).strip().splitlines()[:2]
            results[" ".join(cmd)] = {"returncode": proc.returncode, "output": " | ".join(out)}
        except FileNotFoundError:
            results[" ".join(cmd)] = {"returncode": 127, "output": "NOT FOUND"}
    return results

def main():
    java_cnt, java_errs = check_java_syntax_sanity()
    json_cnt, json_errs = check_json_validity()
    inv_errs = check_r4_invariants()
    reg = check_r3_regression_sha256()
    env = probe_env()

    summary = {
        "project_root": str(ROOT),
        "static_checks": {
            "java_files_checked": java_cnt,
            "java_syntax_sanity_errors": java_errs,
            "json_files_checked": json_cnt,
            "json_errors": json_errs,
            "r4_invariant_errors": inv_errs,
        },
        "r3_regression_sha256": reg,
        "environment_probe": env,
        "blocked_runtime_checks": [
            "./gradlew test (requires JDK 17 javac + Gradle + Maven Central/Forge/GeckoLib download)",
            "./gradlew build (requires JDK 17 javac + Gradle + network)",
            "Minecraft 1.20.1 Forge 47.2.20 live client/server gameplay acceptance",
        ],
    }
    print(json.dumps(summary, ensure_ascii=False, indent=2))
    has_err = bool(java_errs or json_errs or inv_errs or reg.get("missing_from_r4") or reg.get("unexpected_modified"))
    sys.exit(1 if has_err else 0)

if __name__ == "__main__":
    main()
