# DMZ-HID-0001 / M1-02 — v0.5.3

Base v0.5.2 b8f28f609dea495d7c53dd5a410593b52db22be1. Stacked on PR #6.
- Existing claims migrate to tier 1 using configured base radii on load; subsequent saves persist actual radii and tier. Base config changes no longer resize saved claims.
- Owner/team member may upgrade exact active core by non-sneaking main-hand iron ingot right-click; materials from main inventory. Default five tiers, +4 horizontal/+2 vertical, 32 × current tier iron; creative bypass. Provisional configurable values; zero cost config disables expansion. Maximum radius 128.
- Protection, overlap (sum of unequal radii), pending reservations, particles, status and read-only homeBounds API use actual dimensions. No change to existing Home API.
- Overlap or pending own relocation denies expansion before charging. Same-owner relocation retains tier while prior active claim exists. Breaking active core removes claim and resets progression. Team transfer unchanged.
- Older versions ignore added NBT fields; downgrade loses expansion behavior. Back up world.
- Pure assertions for unequal tangency, reservations, max tier/cap and cost.

Runtime acceptance (not performed by CI):
1. Back up v0.5.2 world; load existing radius 12/12 claim, inspect tier 1.
2. Own active core + 32 iron upgrades to tier 2, radius 16/14; exactly 32 consumed. Repeat tiers 3–5 (64/96/128); insufficient, max tier and disabled config consume nothing.
3. Separate team at x=28 from tier-1 core: both base radius 12, expansion blocked at tangency; no cost. At x=29 expansion allowed. Verify vertical boundary separately.
4. Verify damage, block protection, particles, status, API and restart match saved dimensions; base config edits don't resize saved claims.
5. Same-owner relocation with new core retains tier, old inactive; active core break resets. Other team cannot upgrade. Test pending placements and rollback.
6. Regression Stash, Med and Trade; dedicated server two clients.

Limitations: old overlapping claims not automatically resolved; scoreboard-name team identity unchanged; placement finalization still deferred to tick end. Expanded rings beyond vanilla 32-block particle range may only appear near boundary. Recipe/cost final balancing and team transfer remain separate decisions.
