# Live Tabletop: Build Plan

_Branch `feature/live-tabletop`. Feature map item 4.7. Written 2026-12-14._

Turns the live session (4.6) into a virtual tabletop: a shared map with tokens in the middle, the
party, NPCs and enemies in a panel on the left, and chat with dice in the bottom-right corner.
Everything a player sees updates live for the whole table.

Legend: ⬜ planned · 🔨 in progress · ✅ done

---

## 1. The screen

```
┌──────────────────────────────────────────────────────────────────────┐
│ ← Campaign   Session 4: Cragmaw Hideout  ● Live   [Map: Cave ▾] [⤢] [End] │
├─────────────┬────────────────────────────────────────────────────────┤
│ ▾ Players   │                                                        │
│  P1 Pip  ♥  │        map: drag to pan, wheel or pinch to zoom         │
│  P2 Wren    │      (P1)  (P2)                                         │
│ ▾ NPCs      │                     (E1)☠  (E2)                         │
│  N1 Sildar  │   (N1)                                ┌──────────────┐ │
│ ▾ Enemies   │                                       │ Chat    ▾  3 │ │
│  E1 Goblin 1│                                       │ [d20] 19 ✦   │ │
│     7/7 HP  │                                       │ Speak as: Pip│ │
│  E2 Goblin 2│                                       │ d2 d4 d6 d8  │ │
│  [+ Enemy]  │                                       │ d10 d12 d20  │ │
│ «           │                                       │ d100 Adv Dis │ │
│             │                                       │ > /roll …    │ │
└─────────────┴───────────────────────────────────────┴──────────────┘─┘
```

**Left panel**
- Collapses to a thin strip (`«`). The Players, NPCs and Enemies groups each collapse too. Both are
  remembered per user in `localStorage`.
- Each row shows the token code (P1, N1, E1), the name, condition icons, and HP for enemies (GM only).
- The NPCs group lists only those on the map on screen; its search finds every NPC you may see, by name,
  title, location or status, for the GM to place.
- Clicking a row centres the map on the token and pulses it. Rows can be dragged onto the map to place them.
- GM-only rows actions: place, hide or reveal, lock, remove from map, edit HP and conditions.

**Map**
- Pan by dragging empty space; zoom with the wheel, a pinch, or `+` / `-`; `F` zooms to fit.
- Tokens are circles with their code (P1, E2) in a colour per group (players blue, NPCs amber,
  enemies red). The code means colour is never the only way to tell groups apart.
- Hovering a token shows its name, and conditions show as small markers around it.

**Chat dock**
- Bottom-right; collapses to a bar with an unread count. It can be widened, and that is remembered.
- Contains the dice tray, the "speak as" picker and the roll-mode setting (everyone / GM / me).

**Top bar**
- Session title and connection status.
- GM: the map picker (switch the players' map, or preview another map without moving the players),
  zoom to fit, "look here" (moves everyone's view to the GM's), and End session.

**Phones and tablets**
- The left panel and the chat become slide-out drawers; the map gets the full screen.

**Accessibility**
- Everything has a keyboard route: arrow keys move the selected token by a small step; `Tab` cycles tokens.
- Roll results are announced to screen readers (they already sit in an `aria-live` list).
- Animations respect `prefers-reduced-motion`.

---

The same table can also be watched on a TV or projector: see 4.21 in the [feature map](FEATURE_MAP.md).

## 2. Who can do what

| Action | GM (OWNER / DM) | Player |
|---|:-:|:-:|
| Upload, rename, delete maps | ✅ | ❌ |
| Switch the players' map; preview another map | ✅ | ❌ |
| See the active map during a live session | ✅ | ✅ |
| See maps that are not active | ✅ | ❌ |
| Place, remove, hide, reveal, lock tokens | ✅ | ❌ |
| Set a token's picture | ✅ | only their own character's |
| Move tokens | any unlocked token | only their own character's token, when unlocked |
| See hidden tokens | ✅ | ❌ never sent to them |
| Fog of war: turn on or off, reveal and hide | ✅ and sees through it | ❌ |
| See tokens in the fog | ✅ | only their own character's; others are never sent to them |
| See enemy HP numbers | ✅ | ❌ (players see a "bloodied" or "down" marker only) |
| Set conditions | any token | their own token |
| Ping | ✅ | ✅ |
| "Look here" (move everyone's view) | ✅ | ❌ |
| Whisper | to anyone | to anyone (the GM can't read other people's whispers) |
| Speak as | any NPC, or as GM | their own characters |

---

## 3. Milestones

Each milestone is committed and tested on its own before the next starts.

### M1: Dice and chat 2.0 ✅

Built as planned, with these decisions:
- Inline rolls go to whoever the message goes to (the table, or a whisper's two people); the roll-mode
  setting applies to the dice tray.
- `/w gm` (or `/w dm`) whispers to every GM at once. A whisper finds the person by username, display
  name, the first word of the display name, or the name of a character they play; an unclear name is a 400.
- `/selfroll` is `/sr` for short; `/me` is also `/emote`.
- Hiding the advantage buttons is a per-user setting in the Commands panel for now; it becomes a
  campaign setting with sheet presets (Phase 5).
- A label after the rolls may start with a number (`/roll 1d20 3 goblins`), because every roll must
  contain dice.

**Dice**
- Several rolls in one command: `/roll 1d20+5 1d20+5` shows each result. A label after the last
  roll applies to all of them (`/roll 1d20+5 1d20+5 Attack`).
- Repeat shortcut: `/roll 3x1d20+5` (at most 10 rolls per command).
- Inline rolls inside chat text: `I swing! [[1d20+5]] for [[1d8+3]]`.
- Roll modes: `/roll` (everyone), `/gmroll` (GM and you), `/selfroll` (only you). A roll-mode setting
  in the dock changes what the dice tray and inline rolls use.
- Dice tray: buttons for d2, d4, d6, d8, d10, d12, d20 and d100, a modifier box, and Adv / Dis
  toggles (which turn `1d20` into `2d20kh1` / `2d20kl1`). Shift-click a die to roll it to the GM.
- d12 is added alongside the dice you listed, since it's a standard die.

**How a roll looks in chat**
- Each die is drawn in its own shape (d4 triangle, d6 square, d8 diamond, d10 kite, d12 pentagon,
  d20 hexagon; d2 a coin, d100 a percentile pair) with its value inside.
- A natural 20 on a d20 is highlighted as a crit; a natural 1 as a fumble.
- Dropped dice (advantage, 4d6kh3) are faded; each roll shows its total, and several rolls sit side by side.
- A short roll-in animation, skipped when reduced motion is on.

**Chat**
- Whisper: `/w Pip meet me outside` (or `/w "Wren the Bold" …`); only the sender and the recipient see it.
- Emote: `/me draws a sword` shows as *Pip draws a sword*.
- Speak as: a picker next to the box. Players pick their own characters; the GM picks any NPC or "GM".
  The dice tray is not tied to 5e: Adv / Dis are toggles that can be hidden per campaign, ready for
  systems without them.
  Rolls and chat show the chosen name, with the real user still recorded.

**Backend**
- `DiceRoller` returns each die (sides, value, kept) as well as the total.
- `live_message.roll_detail` (JSON) stores the rolls, so the chat drawing never re-parses text.
  Older messages without it still display from their breakdown text.
- The JSON shape leaves room for other game systems (Phase 5): each die records its sides and value
  plus optional flags (kept, exploded, success), and each roll can carry an optional outcome
  (successes counted, a target met or missed, a result band). Only the 5e-style fields are filled in
  on this branch, so later dice types add data without changing the format.
- New audience: `WHISPER` (author plus one recipient), with `recipient_id`.
- `live_message.speaker_name` and `speaker_kind` (USER / CHARACTER / NPC).
- Migration V12.

**Tests**
- Parser: several expressions, `3x`, inline rolls, d2 and d12, limits.
- Service: whisper and selfroll delivery, speak-as rules (a player can't speak as another player's
  character or as an NPC).

### M2: Maps and uploads ✅

Built as planned, with these decisions:
- Until M3 adds the active map, players can't list or open any map (the image and details are 404 for
  them, as if the map didn't exist), so a GM can prepare maps without spoiling them.
- Image sizes are read from the file header without decoding the picture, so a hostile file can't use
  up memory. GIF and SVG are refused (SVG can carry scripts).
- Files are deleted only after the database change commits: deleting a map, or a whole campaign (its
  `campaigns/{id}/` folder). An upload whose row fails to save removes its file again.
- The image is served with `X-Content-Type-Options: nosniff` and a private 7-day cache; a map's picture
  never changes (a new picture is a new map).
- Uploaded files live in `backend/uploads/` locally (gitignored).

- `StorageService` interface with a local-disk version (`app.storage.dir`), so S3-compatible storage
  can be added later.
- `campaign_map`: name, storage key, width, height, content type, size, optional `location_id`
  (SET NULL), created by. Migration V13.
- Endpoints: upload (multipart, GM), list, get image (members; players only the active map while
  live), rename, link to a location, delete.
- Upload checks: real PNG, JPEG or WebP by the file's first bytes (not its name), at most 15 MB, at most
  8192 × 8192 pixels. Stored under a random name.
- Frontend: a Maps panel in the campaign workspace (GM upload, list, rename, delete). Images are
  fetched with the login token and shown from a blob URL, since `<img>` can't send the token.
- Tests: non-image, too large, outsider, a player asking for a map that isn't active.

### M3: The tabletop layout ✅

Built as planned, with these decisions:
- `PUT /live/map {mapId}` shows a map (null puts it away) and writes a chat line ("Gwen showed the map
  Cragmaw Cave."). Showing the map already shown does nothing. It needs a running session (409).
- Players may open a map's image and details only while it is the shown map of the running session;
  they still never list maps. Deleting the shown map takes it down for everyone first.
- The GM's picker previews a map on their own screen (an amber "Preview: only you see this" banner),
  and **Show to players** puts it on everyone's.
- Double-click zooms in (Shift + double-click zooms out). The zoom level shows in the corner.
- The chat dock has a wide / narrow toggle instead of a drag handle; open or closed, wide or narrow,
  and the panel groups are remembered in the browser.
- Rows in the party panel are plain for now: codes, centring on a token and placing come with tokens
  (M4), and so do enemies. `Esc` closes the commands list; there is nothing to deselect yet.
- Without a running session the page keeps the "No live session is running" card; the tabletop
  opening for the GM between sessions comes with tokens (M4).
- The app sidebar now starts collapsed on screens under 768 px wide, so the tabletop gets the width.

- The live page becomes the screen in section 1: top bar, left panel, map, chat dock.
- Map viewer built in-house (pointer events and a CSS transform; no library): pan, zoom, pinch, zoom to fit.
- `live_session.active_map_id`: what the players see. The GM's preview map is kept only in the GM's
  page, so previewing never moves the players. Migration V14.
- New events: `MAP_CHANGED`.
- Keyboard shortcuts: `F` fit, `+` / `-` zoom, `C` toggle chat, `[` toggle the left panel, `Esc` deselect.
- Phone and tablet drawers.

### M4: Tokens ✅

Built as planned, with these decisions:
- Colour per token was left out: the group sets the colour (players blue, NPCs amber, enemies red),
  and the code letter means colour is never the only cue. Pictures came with 4.11 and keep
  the code and the group's colour.
- Players load tokens only for the map shown in the running session; between sessions and for other
  maps they get 404, and no token events. Hidden tokens are left out of loads and events; hiding one
  sends players `TOKEN_REMOVED`, revealing it sends `TOKEN_ADDED`.
- Since 5.5 a character's token shows the HP and conditions of its sheet, if the template has those roles.
- HP numbers go only to the GM and to a character's owner. Everyone else gets `health`: `BLOODIED`
  (at or under half) or `DOWN` (0 or less).
- Players may move their own unhidden, unlocked character token, and set its conditions; nothing else.
- A GM-only NPC starts hidden when placed. Placing the same character or NPC twice on one map is 409.
- Undo (GM, up to 20 steps, this page only): moves go back to where they were; removals are put back
  through `POST /tokens/restore`, which keeps the token's number.
- Between sessions the GM gets the tabletop ("Table setup · not live") with the map picker, tokens and
  a Start button; chat waits for the session. Players still get the waiting card.
- Shortcuts added: arrows nudge the selection (Shift for bigger steps), `Tab` / `Shift+Tab` cycle
  tokens, `Esc` deselects, `Delete` removes (GM), `Ctrl+Z` undoes (GM). Clicking a row centres the map
  on its token and flashes it.


- `map_token`: map, kind (PC / NPC / ENEMY), `player_character_id` or `npc_id` (both CASCADE) or an
  enemy name, number, x and y (stored as fractions of the image's width and height, so a grid and
  scaling won't move anything), hidden, locked, size (default 1), rotation (default 0), HP and max HP,
  conditions (a list), colour. Migration V15.
- Numbering: per map and per kind (P1, P2…). Adding "Goblin × 3" makes E1 Goblin 1, E2 Goblin 2,
  E3 Goblin 3. Numbers aren't reused within a map until it's cleared.
- Tokens stay on their map between sessions, so the GM can set up an encounter beforehand (the
  tabletop opens for the GM even when no session is live).
- Placing: drag a row onto the map, or use Place (puts it in the centre).
- Moving: the token moves on your screen straight away and is saved when you drop it. If two people
  drop the same token at the same moment, the later drop wins. Each move carries the token's version
  so a stale move is visible in the logs.
- Multi-select (drag a box, or Shift-click) and move together.
- Lock: locked tokens can't be dragged (handy for scenery and parked tokens).
- Hide and reveal. Hidden tokens go only to the GM's private channel; revealing one sends it to everyone.
- Enemy HP and conditions. HP is a plain current / max pair, and conditions are a list of names
  with a starting set (prone, poisoned, stunned, concentrating…) that the GM can add to, so nothing is
  tied to one game system. Players see "bloodied" (at or under half HP) and "down" (0 HP), never the
  numbers. Once sheets exist (Phase 5), a character's token reads HP from the sheet's `hp` role.
- Undo the GM's last move or removal (`Ctrl+Z`), a few steps back, in the page.
- New events: `TOKEN_ADDED`, `TOKEN_MOVED`, `TOKEN_UPDATED`, `TOKEN_REMOVED`.
- Tests: hidden tokens never appear in a player's page load or events; HP numbers never reach
  players; players can move only their own unlocked token.

### M5: Pings and "look here" ✅

Built as planned, with these decisions:
- Hold still on the map for half a second (mouse, pen or finger) to ping. Holding on a token doesn't
  ping. Each person's pings have their own colour, with their name, and fade after about two seconds.
- A ping on the map the table sees goes to everyone. A GM's ping on a map only GMs are looking at
  (a preview, or setting up between sessions) goes to GMs only. Players may ping only the shown map
  of the running session (anything else is 404, as if it didn't exist).
- At most 5 pings in 3 seconds per person (429 after that), and 2 "look here"s a second. The limit is
  kept in memory, which suits one server.
- "Look here" (GM, the eye button or `L`) needs the shown map on the GM's screen. It sends the point
  in the middle of the GM's screen and the zoom as a multiple of "fit to screen", so it means the
  same on a phone and on a big monitor. Everyone's view glides there, with "Gwen moved your view".
- Neither is stored or written to chat.


- Ping: hold a click (or long-press) on the map for a ripple everyone sees, with the pinger's name.
  Not stored. At most a few per second per user.
- "Look here" (GM): moves everyone's view to the GM's current view.
- New events: `PING`, `VIEW`.

### M6: Hardening and docs ✅

- Fixes found in review:
  - A member removed from a campaign (or leaving it) had any open live connection kept open, and
    went on hearing the table until they reloaded. Their connections are now closed once the removal
    commits; their page reconnects and the campaign's topic is refused.
  - Deleting a character or NPC removed its tokens in the database without telling anyone; now
    everyone gets `TOKEN_REMOVED` first.
  - Two token adds at the same moment could collide on a number (409). The map row is now locked
    while numbers are handed out.
- Frontend tests (Vitest, `npm test`, run in CI): the tabletop's pure logic was moved into small
  modules and tested: merging chat and token updates, box and Shift selection, arrow nudges, Tab
  order, ping colours, the dice tray's commands and crit / fumble highlighting.
- End-to-end WebSocket checks with a GM, a player, a member being removed and an outsider, run
  against one build: live session and chat, whispers and speak-as, map uploads, showing maps,
  tokens (hidden, HP, who may move what), pings and "look here", and the fixes above. All 190 checks
  passed. The outsider got 403 from every endpoint and could not subscribe.
- Performance: a 6000 × 4000 map with 100 tokens. Panning fitted and at 800 %, and dragging all
  100 selected tokens together, all stayed at the display's frame rate (about 11 ms a frame, none
  over 13 ms) in Chrome; the 100-token drop saves in one request.
- Still open, not in this branch: the npm audit warnings in existing dependencies (see
  CURRENT_STATE); NPC visibility changes don't hide or reveal that NPC's tokens (the GM hides the
  token); rate limits are per server.

---

## 4. Data summary

| Migration | Change |
|---|---|
| V12 | `live_message`: `roll_detail` (JSON), `recipient_id`, `speaker_name`, `speaker_kind`; audience gains `WHISPER` |
| V13 | `campaign_map` |
| V14 | `live_session.active_map_id` (SET NULL) |
| V15 | `map_token` |

Events on the existing channels: `MAP_CHANGED`, `TOKEN_ADDED`, `TOKEN_MOVED`, `TOKEN_UPDATED`,
`TOKEN_REMOVED`, `PING`, `VIEW`. Anything about a hidden token, and enemy HP, goes only to the GM's
private channel; players get a version without the numbers.

---

## 5. Not on this branch

These are planned in the [feature map](FEATURE_MAP.md):

| Item | Feature map |
|---|---|
| ✅ Initiative tracker in the left panel (done) | 4.3 |
| ✅ Grid, snapping, scale, ruler, area shapes (done; square grids only) | 4.8 |
| ✅ Fog of war (done; revealed by hand, and the picture itself is only covered in the browser) | 4.9 |
| Drawing and text on the map | 4.10 |
| ✅ Custom token images (done; custom colours were left out) | 4.11 |
| ✅ Handouts (done) | 4.12 |
| ✅ Safety tools (lines and veils, X-card; done) | 4.13 |
| ✅ Past session chat log and recap (done) | 4.14 |
| ✅ HP and conditions linked to character sheets (any system, through the sheet's roles; done) | 5.5 |
| Dice for other systems: success counting, roll-under, exploding, Fate dice | 4.1 v3 with Phase 5 presets |
| Dropping a whole encounter onto the map | 6.3 (on hold) |
| 💡 Dynamic lighting and vision, ambient audio, 3D dice | 4.15–4.17 |
