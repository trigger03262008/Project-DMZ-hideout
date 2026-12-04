# Hideout v0.6.1 — shared Stash view synchronization

Base v0.6.0 3a381ee4da157e0654051afe654f4f356e889b68, stacked on PR #9.

- On storage revision or view rebuild, publish a new 30-bit generation via two 15-bit container data fields. Client acknowledges it in its container tick. Server rejects clicks before acknowledgement or when its storage revision is stale; resends authoritative contents. Custom lock requests must match current menu and acknowledged generation. All Stash screen custom requests carry menu ID.
- Quick-craft gesture headers are tied to the generation; a changed view cannot finish an earlier drag. Clamp scroll deltas to avoid overflow.
- Facility protocol 4: both endpoints update. No NBT, registry or external API signature changes.
- Pure gate tests cover stale/valid acknowledgement, invalidated drags and split generation reconstruction. Existing CI tests remain.

Runtime tests: back up a world; two users open shared stash with different filters/sorts. Change stacks from A while B clicks, swaps, shift-clicks or drags; ensure stale operations resync and do not affect another item. Check rapid search/scroll/lock, cursor items, close/reopen, full stash, permissions, trade/medical interactions and restart. Test with network delay and optional Inventory/Mouse Tweaks. Confirm item counts/NBT across all involved inventories.

Limits: acknowledgement is a conservative per-view gate, not a distributed transaction or proof of no duplication. Input during sync may be dropped, and rapid drag/sort may require retry. Actual network ordering, vanilla quick-craft interaction and multi-MOD operation need runtime validation; automatic updates may temporarily reduce responsiveness during frequent shared edits.
