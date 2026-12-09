# Hideout 1.0.0 QA release gates

Feature freeze at v0.8.6 (42116bf179f0c0eea17ca132d6df7e62935e094d, CI 48069264035 PASS).
The RC branch has a real two-parent merge with main c579ca4801b54a1da717b610ae979fc8b7cde040 (PR #12).
Keep main untouched until the integration PR is validated. No v0.9 infrastructure changes.

Reference PDA RC2 31d6c4d6, RC3 9551d4bd, RC4 d755c3ed, RC5 51ad7099: packaged dedicated server runner, opt-in server fixture, development graphical smoke, GUI checkpoints and actual world staging. Hideout requires its own test evidence; PDA passes are not Hideout passes.

| Gate | Required evidence | RC1 status |
|---|---|---|
| 0 | Exact source merge, Forge build, static and pure regression | pending CI |
| 1 | Exact packaged JAR SHA-256, Forge dedicated ready, command registration, clean stop, level.dat | implemented, not run |
| 2 | Live JVM detached zone/owner/stash NBT fixtures; legacy handler migration, no loss/duplication | initial fixture implemented, not run |
| 3 | Graphical development client startup, title frames, registration, clean exit; separately packaged client | not implemented |
| 4 | Stash, Med, Trade, Upgrade GUI render/input and invalid actions, supported scales; core/hammer/salvage interactions | not implemented |
| 5 | Real disposable world, actual placement/cancel, enrollment, upgrade, save/restart, rollback and two-player ownership | not implemented |
| 6 | Pinned PDA/Health/Inventory/Traders/Loot jars, dedicated and graphical client, live transaction/reconnect | not implemented |

Gate 2 uses in-memory SavedData, detached StashBlockEntity instances and isolated FakePlayer profiles for ownership. It does not cover actual multiplayer, team membership transition, packet delivery or live world saves. Test-only command requires explicit JVM property, dedicated console, permission 4. Runner refuses existing worlds/properties/mods, loopback online mode, no RCON. No use against real saves. Include exact commit, job ID, hashes, logs, test results and blockers. Missing evidence, failed or skipped required jobs are NOT passes.

Release blockers: item loss/duplication, save migration failure, unauthorized access, stale GUI transactions, crash/deadlock, missing integration evidence. Do not publish v1.0.0 or start new infrastructure features until all gates pass. Next RC extends verified baseline, not a parallel gameplay branch.
