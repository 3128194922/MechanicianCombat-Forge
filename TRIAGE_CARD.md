# MechanicianCombat Runtime Triage Card

> Optional-mod warnings and external network timeouts are not primary failure evidence. Always identify the earliest causal exception first.

| Failure signature | First action | Do not do |
|---|---|---|
| `NoClassDefFoundError` containing `$` | Verify deployed and built jar SHA/entry counts; inspect actual classloader | Do not install optional mods from unrelated Mixin warnings |
| `ClassNotFoundException` for a Minecraft class | Check loader/mapping namespace and duplicate mixed-platform jars | Do not assume gameplay state is corrupt |
| Mixin apply/target failure | Compare mapped target descriptor and mod version | Do not treat every missing optional target as fatal |
| Dependency download timeout | Switch to a documented mirror; rerun build | Do not use it to rank mod health |
| Startup crash | Read the oldest `Caused by`, then the first mod-owned frame | Do not start with the largest stack trace |
| Ammo/UI mismatch or rollback | Compare server inventory, saved ledger and client mirror | Do not trust client-reported damage or hit results |
| Data lost after restart | Check item schema version and pending transaction ledger | Do not clear player data as the first fix |

## Standard Evidence Bundle

1. Tested jar SHA-256 and entry count.
2. `artifact-manifest.json`.
3. `latest.log`.
4. Newest matching `crash-reports/*.txt`.
5. Reproduction steps and whether multiplayer was active.
