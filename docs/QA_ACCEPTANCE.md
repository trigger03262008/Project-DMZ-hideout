# Hideout 1.0.0 QA release gates

Feature freeze at v0.8.6 (42116bf179f0c0eea17ca132d6df7e62935e094d, CI 48069264035 PASS).
The RC branch has a real two-parent merge with main c579ca4801b54a1da717b610ae979fc8b7cde040 (PR #12).
Keep main untouched until the integration PR is validated. No v0.9 infrastructure changes.

Reference PDA RC2 31d6c4d6, RC3 9551d4bd, RC4 d755c3ed, RC5 51ad7099: packaged dedicated server runner, opt-in server fixture, development graphical smoke, GUI checkpoints and actual world staging. Hideout requires its own test evidence; PDA passes are not Hideout passes.

| Gate | Required evidence | Latest recorded status |
|---|---|---|
| 0 | Exact source merge, Forge build, static and pure regression | RC1 PASS |
| 1 | Exact packaged JAR SHA-256, Forge dedicated ready, command registration, clean stop, level.dat | RC1 PASS |
| 2 | Live JVM detached zone/owner/stash NBT fixtures; legacy handler migration, no loss/duplication | RC1 PASS (detached fixtures only) |
| 3 | Graphical development client startup, title frames, registration, clean exit; separately packaged client | RC2 development PASS; packaged client not run |
| 4 | Stash, Med, Trade, Upgrade GUI render/input and invalid actions, supported scales; core/hammer/salvage interactions | RC3 retry PASS (standalone, GUI scale 2); other scales/integrations pending |
| 5 | Real disposable world, actual placement/cancel, enrollment, upgrade, save/restart, rollback and two-player ownership | RC4 PASS (single player transactions and dedicated readback); two-player not run |
| 6 | Pinned PDA/Health/Inventory/Traders/Loot jars, dedicated and graphical client, live transaction/reconnect | RC5 initial tests implemented; CI pending, reconnect pending |

Gate 2 uses in-memory SavedData, detached StashBlockEntity instances and isolated FakePlayer profiles for ownership. It does not cover actual multiplayer, team membership transition, packet delivery or live world saves. Test-only command requires explicit JVM property, dedicated console, permission 4. Runner refuses existing worlds/properties/mods, loopback online mode, no RCON. No use against real saves. Include exact commit, job ID, hashes, logs, test results and blockers. Missing evidence, failed or skipped required jobs are NOT passes.

Release blockers: item loss/duplication, save migration failure, unauthorized access, stale GUI transactions, crash/deadlock, missing integration evidence. Do not publish v1.0.0 or start new infrastructure features until all gates pass. Next RC extends verified baseline, not a parallel gameplay branch.

## Execution record
- RC1 head 8beeb6bd3a21b6f8e7362b7039e4f5d5afdf877d, run 48236578028: all three jobs PASS. Dedicated log contains HIDEOUT_SERVER_DATA_SMOKE_PASS zones owners stash legacy_nbt. Tested JAR SHA-256 a81713ea8ad97903572f0fc993e9e1083e41592e83b77e3fb3b883198fa0a077.
- RC2 extends the same integration PR #13 branch; the branch name still contains rc1 to preserve the PR. Version/artifact are 1.0.0-rc2. RC1 commit remains immutable in history. No gameplay changes.
- Development client: virtual display, Mesa software graphics, isolated first-run options, three rendered title frames, four menu screen registrations, five facility blocks and resource presence. Verifier rejects missing/fail markers and nonzero exit. No world, actual facility rendering, packet delivery or packaged-client verification yet.

- RC2 head 16840560a9d628b6dc718db8115e90047a632475, run 48241185885: all four jobs PASS, title checkpoint confirmed. Development client only.
- RC3: same draft PR #13. Disposable creative flat integrated world; actual server menus open via facility use, actual ScreenEvent.Render.Post frames and mouse input. Stash filter packet sync; Med tabs and disabled Lv3 display fixture; Trade tabs, source toggle and absent Traders settlement buttons; Upgrade core gate and close. Server verifies original Stash counts, facility tier and closed menus. Test requires both title and GUI checkpoint + clean process exit. Setup directly places fixture blocks; this is not a construction, restart or actual crafting/trading test. Client-only synthetic recipe never registered server side. Core and salvage have no dedicated screen; their interactions remain RC4/RC5. Only default GUI scale tested; other scales and external MODs pending.

- RC3 head a820021f83e86a51a2d254a4794f60ea4805a9f4, run 48241811037: Forge build, pure regression and packaged dedicated runtime PASS. Development client title checkpoint PASS; integrated flat world creation/join PASS. GUI fixture failed at stage 0 before placing any facilities: "GUI fixture requires sufficient resolution". No facility GUI checkpoint passed. Xvfb screen dimensions alone do not set Minecraft's window dimensions. Retry explicitly launches a 1280x720 window inside a 1600x900 virtual screen, seeds matching overrides and retains GUI scale 2. Log actual framebuffer and scaled GUI dimensions; retain strict size precondition. No production layout, menu or transaction behavior changed. RC4 blocked until GUI checks pass.

- RC3 retry 3df0eda9f9e57b7eaebb760fbaa522e7088c65d3, run 48242384574: all four jobs PASS, framebuffer 1280x720 scaled 640x360, stages 0..16 and GUI conservation checkpoint completed.
- RC4 continues the same disposable creative fixture after RC3, changes the real player to survival and tests real ItemStack.useOn Forge canceled/accepted placement, delayed enrollment, paid core upgrade, insufficient-material rejection and actual facility upgrade GUI confirmation, stale button rejection and tagged paper quick-move via real client menu click. Records expected live zone, enrollment UUIDs, full stash handler NBT and player inventory in a CI-only manifest. After clean client exit, installs a fresh dedicated Forge server, copies the generated world and loads the exact built RC4 JAR. Console-only opt-in readback checks persisted core/tier/radius, facilities/tier/identity, stash owner/lock/all NBT, and saved player inventory. No source world mutation by restart runner. Actual client shutdown and dedicated readback required; not a crash recovery or two-player test. RC4 results pending. No gameplay changes. Do not merge PR #13 or advance to RC5 before required RC4 checks pass.

- RC4 c5116c22dbbcaf7ce5c206fe40b048969682ac9d, run 48243043945: all four jobs PASS including world transaction and dedicated restart markers.
- RC5 locks five dependency artifacts by commit/run/name/version, checks successful source CI, records SHA256 and validates mods.toml. Private artifact access requires DMZ_CI_READ_TOKEN on Hideout with Actions read for all dependencies; existence and permissions not confirmed. Packaged dedicated startup plus real registry check; ForgeGradle client uses deobfuscated exact dependency jars and an isolated world. Initial tests exercise Health craft/paid heal through PDA, Traders purchase/sale through Hideout Stash, Loot salvage and Inventory metadata/rig bridge. No changes to dependency repos. Integration test uses actual APIs and server menu, not full GUI purchase click or rig equip/unequip, reconnect or two-player transaction. RC5 pending CI; do not treat as release certification.
