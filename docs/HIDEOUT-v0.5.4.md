# Hideout v0.5.4 — ownership and team sharing

Based on v0.5.3 (376b186a3a42e9ec61213539ef36a27d78d61006), stacked on PR #7. No central-management process.

- A player retains access to a personal UUID-owned core after joining a scoreboard team; other team members do not gain access automatically. New placements continue to target current team, or solo UUID when not in a team. Personal and team claims may coexist if already registered, but do not automatically merge or transfer.
- /hideout status shows current home and separate personal core with size/tier; localized JA/EN. /hideout share previews, /hideout share confirm transfers personal claim to current team, no OP required. Confirm validates live team, ownership, dimension, loaded physical core, distance <=8, non-spectator, no existing team claim or pending placement for either owner. No material consumption. Coordinates and size preserved. Stash ownership and sharing unaffected. No automatic reverse transfer.
- Existing NBT schema, APIs and registry IDs unchanged. Team identity still uses scoreboard names: deletion/recreation can regrant access; no silent team takeover policy introduced.
- Pure ownership rules and queue regression checks added. CI is not runtime acceptance.

Runtime checks: join team with existing personal core; original player retains access but other members cannot modify it. Share preview does not alter ownership. Confirm from far away, spectator, existing team core, or pending placement must fail. Successful transfer preserves level/radius, location and restart state; teammate gains access and a player leaving team loses access. Check separate stash owner/locks remain unchanged, both languages and previous expansion behavior. Back up the world first.
