# Hideout v0.6.2

Base v0.6.1 d5de8c26bddbb7aba65876e4a911924e68e3ac55, stacked on PR #10.

- Owner-only Compact builds independent copies, preserves locked coordinates and merges only compatible stacks with identical serialized data apart from Count, observing stack limits. Oversized existing stacks are retained.
- Deposit all is available to authorized users with an acknowledged view and empty cursor. Uses existing shift-transfer path for native main inventory slots 9–35 only; overflow stays at source. Excludes hotbar, armor, offhand, rig/pouch storage. Optional Inventory public syncExternalStorage API is resolved before mutation; if unavailable, bulk deposit fails closed. Sync failure after commit is logged, not duplicated/refunded.
- Automatic stash insertion tries existing compatible stacks before empty slots; locked cells excluded. No changes to registry IDs, NBT, external API signatures or capacities. Facility protocol 5 requires matched endpoints.
- Pure packing tests cover locked indices, differing tags, conservation, oversized stacks, empty input and repeat compaction. Does not exercise actual Minecraft capabilities or networking.

Runtime: back up save. Compare complete item counts and NBT before/after compact on partially full, full and locked stash. Check identical/different gun, food freshness, magazine, custom name, durability and capability payloads. Verify owner-only compact, shared deposit, cursor nonempty rejection, stale view rejection, full storage overflow, 27 main slots only, Inventory multi-cell grid anchors/sync, two players simultaneously, Med/Trade and restart. GUI placement and actual item capability behavior still require real tests. No automatic ongoing sorting; explicit user button only.
