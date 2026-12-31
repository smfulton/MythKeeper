# MythKeeper: Feature Map & Build Plan

_Companion to [CURRENT_STATE.md](CURRENT_STATE.md) and [LIVE_TABLETOP_PLAN.md](LIVE_TABLETOP_PLAN.md). Updated 2026-12-19._

Legend: ✅ done · 🔨 in progress · ⬜ planned · 💡 stretch

The phases are ordered by dependency. Each one ships a vertical slice: migration → entity/repo →
service with permission rules → controller → frontend service/types → UI → tests.

```
Phase 0 Foundation ✅ ─► Phase 1 Campaign core ✅ ─► Phase 2 Play content ✅ ─► Phase 3 World
                                                                                  │
            ┌─────────────────────────────────────────────────────────────────────┘
            ▼
Phase 4 Live play (live session ✅, tabletop 🔨, combat, map tools)
            │
            ├─► Phase 5 Characters (sheet engine, presets: 5e first)  ─► Phase 6 Compendium ⏸ on hold
            │
            └─► Phase 7 Running the campaign (scheduling, notifications, loot, journals)

Phase 8 Accounts & community, and Phase X Platform, run alongside every phase
```

**The live tabletop has its own detailed plan: [LIVE_TABLETOP_PLAN.md](LIVE_TABLETOP_PLAN.md).**

---

## Phase 0: Foundation ✅

| Feature | Backend | Frontend | Notes |
|---|:-:|:-:|---|
| Register / login / JWT | ✅ | ✅ | 1 h token, BCrypt |
| Campaign CRUD | ✅ | ✅ | Delete is OWNER only |
| Membership + roles | ✅ | ✅ | OWNER / DM / PLAYER |
| Invite codes + join | ✅ | ✅ | 7-day expiry |
| Player characters CRUD | ✅ | ✅ | Built in this pass |
| Consistent error model | ✅ | ✅ | `{message}` + `getErrorMessage()` |

## Phase 1: Campaign core ✅

| # | Feature | Scope | Size |
|---|---|---|---|
| 1.1 | ✅ **Member management** | OWNER can promote/demote DM, remove a member; a member can leave. `PATCH/DELETE /campaigns/{id}/members/{username}` | M |
| 1.2 | ✅ **Invite management** | List active invites, revoke, choose role (PLAYER/DM) and expiry; expired codes answer like wrong ones | S |
| 1.3 | ✅ **Dashboard stats** | `GET /users/me/summary` (campaigns, my characters, visible sessions, visible active quests) | S |
| 1.4 | ✅ **Header titles & breadcrumbs** | Per-route title, campaign name, breadcrumb, browser tab title | S |
| 1.5 | ✅ **My Characters page** | `/characters` across all my campaigns (enables the sidebar item); `GET /users/me/characters` | S |
| 1.6 | ✅ **API docs** | springdoc-openapi (Swagger UI at `/swagger-ui.html`), permitted in security | S |
| 1.7 | ✅ **Settings / profile** | Change display name and password, theme (enables the Settings item). Still to add: change email. Changing the password signs out other devices | M |

## Phase 2: Play content ✅

| # | Feature | Data model sketch | Notes |
|---|---|---|---|
| 2.1 | ✅ **Session log** | `game_session(id, campaign_id, number, title, played_on, summary_md, gm_notes_md, visibility)` | Markdown editor; GM-only notes hidden from players |
| 2.2 | ✅ **NPCs** | `npc(id, campaign_id, name, title, status[ALIVE/DEAD/UNKNOWN], description, gm_notes, visibility)` | GM-authored; players see a public view. Linked to a location ✅. Portraits ✅ (4.11) |
| 2.3 | ✅ **Quests** | `quest(id, campaign_id, title, status[ACTIVE/COMPLETED/FAILED], reward, description, gm_notes, visibility, giver_npc_id, location_id)` | Hidden quests use `visibility = GM_ONLY` instead of a HIDDEN status. Still to add: objectives checklist, several NPCs/locations per quest |
| 2.4 | ✅ **Visibility rule** | Shared `Visibility {PUBLIC, GM_ONLY}` + service helper | Reused by 2.1–3.x |
| 2.5 | ✅ **Search** | Postgres full-text plus plain-text match across sessions, quests, NPCs, locations and characters; results jump to the item | Still to add: a GIN index if campaigns get large, search across all my campaigns |

## Phase 3: World building

| # | Feature | Notes |
|---|---|---|
| 3.1 | ✅ **Locations & regions** | Self-referencing `location(parent_id)` tree with types; NPCs link to it (quests will too) |
| 3.2 | ✅ **Image uploads** | Built in the tabletop branch (M2) behind a `StorageService` interface; local disk first, S3-compatible later (X.11). Then reused for NPC portraits, character portraits, location images and handouts |
| 3.3 | ✅ **Maps** | Built in the tabletop branch (M2): a GM-only Maps panel; a map can link to a location. 💡 Pins on a map linking to child locations, NPCs and notes |
| 3.4 | **Lore entries & links** | Generic wiki pages with `[[links]]` between entities, and a markdown editor shared by every long text field |
| 3.5 | **Factions & organisations** | Name, goals, members (NPCs, characters), reputation with the party, GM notes, visibility |
| 3.6 | **Items & magic items (campaign)** | Unique items in the world: who holds it, where it is, its history. Feeds party loot (7.3) |
| 3.7 | 💡 Relationship graph | NPC ↔ NPC / faction edges, visualized |
| 3.8 | 💡 Timeline & in-world calendar | Sessions and events on the campaign's own calendar; custom months and weekdays |

## Phase 4: Live play

| # | Feature | Notes |
|---|---|---|
| 4.1 | ✅ **Dice roller** | Server-side parser and roller (`1d20+5`, `2d20kh1`, `4d6kh3`, `d%`). Version 2 ✅ (tabletop M1): several rolls per command, `3x`, inline `[[ ]]`, d2 and d12, drawn dice, tray, advantage toggles. Version 3 with the presets that need it (5.7): Fate dice and bonus / penalty dice for d100 first, dice pools with the Blades style preset; success counting and exploding dice later. Roll-under and result bands already work on sheets (see [the review](systems/README.md)) |
| 4.6 | ✅ **Live session** | Started from a session log entry. Real-time chat over STOMP/WebSocket, `/roll`, `/gmroll`, `/note` (private), `/pubnote` (summary), `/dmnote` (GM notes) |
| 4.7 | ✅ **Live tabletop** | Shared map with numbered tokens (P1 / N1 / E1), collapsible Players / NPCs / Enemies panel (NPCs on the map, with a search for the others), chat dock, hidden tokens, enemy HP and conditions, pings, "look here", whispers, emotes, speak-as. Built on `feature/live-tabletop` (M1–M6). See [LIVE_TABLETOP_PLAN.md](LIVE_TABLETOP_PLAN.md) |
| 4.3 | ✅ **Initiative tracker** | Built on `feature/initiative`. In the tabletop's left panel: roll initiative for tokens (using the sheet's `initiative` role once Phase 5 exists, a typed roll before that), sort, current turn highlighted on the map, round counter, condition durations, "end turn" for players. Some systems have no initiative order, so the tracker can be switched off per campaign |
| 4.8 | ✅ **Grid & measuring** | Built on `feature/grid-measuring`; hex grids are still open. Square grid (hex later), cell size and offset fitted to the map, snapping, scale (5 ft per square), ruler, area shapes (cone, circle, line, cube), token sizes (the size column exists from 4.7). Dragging with the right or middle button moves the map whatever tool is on, over tokens too (`feature/right-drag-map`) |
| 4.9 | ✅ **Fog of war** | Built on `feature/fog-of-war`. The GM reveals and hides areas by hand; players see only revealed areas. What is in the fog stays on the server, except the picture itself, which is only covered in the browser. See the details below |
| 4.10 | ✅ **Drawing & text on the map** | Built on `feature/map-drawing`. GMs and players draw freehand, shapes and text in their own color; an eraser rubs out parts; undo; GM-only drawings. See the details below |
| 4.11 | ✅ **Custom token images** | Built on `feature/token-images`. A character or NPC has one picture that all its tokens show; enemies get one on the map, alone or as a group. The code stays on a label in the group's colour. See the details below |
| 4.12 | ✅ **Handouts** | Built on `feature/handouts`. The GM shows a picture, a text or both to everyone or to chosen players; it opens on their live page and stays in their handouts list. See the details below |
| 4.13 | ✅ **Safety tools** | Built on `feature/safety-tools`. Lines and veils that the whole table reads and adds to, and an anonymous X-card on the live page that only tells the GMs "someone tapped it". See the details below |
| 4.14 | ✅ **Session chat log & recap** | Built on `feature/session-chat-log`. Read a past live session's chat and rolls from its session log entry; draft the summary from its `/pubnote` lines. See the details below |
| 4.2 | (moved to 6.2) | Encounters and monsters are part of the compendium phase |
| 4.4 | 💡 AI helpers | Draft an NPC, a tavern, a session recap or loot with an LLM, always as a draft the GM edits |
| 4.5 | (moved) | PDF export is 7.8; notifications are 7.2 |
| 4.15 | 💡 Dynamic lighting & vision | Walls, doors, light sources, darkvision |
| 4.16 | 💡 Ambient audio | GM playlists that play for everyone |
| 4.17 | ✅ **3D dice** on the table screen | Built with 4.21. 💡 On the players' own live pages too |
| 4.18 | **Voice channel link** | A Discord or other voice link on the campaign, one click from the live view. Built-in voice and video is not planned |
| 4.19 | ✅ **Creature sizes** | Built on `feature/token-sizes`. Tokens use the 5th Edition sizes, Tiny to Gargantuan, instead of a plain 1–6. Characters and NPCs have a size that their tokens start with. See the details below |
| 4.20 | ✅ **Nameplates & enemy groups** | Built on `feature/token-groups`. Code and name under each token, Small drawn smaller, up to 50 enemies at a time, and enemy groups the GM collapses, hides and locks as one. See the details below |
| 4.21 | ✅ **Table screen** | Built on `feature/table-screen`. The live table on a TV or projector: a private, watch-only link with the map, initiative, public dice and handouts, controlled from the GM's live page. See the details below |

### 4.21 Table screen: details

For a group in one room: the GM opens `/screen#CODE` on a TV, a tablet or a second window. No sign-in, and nothing on it can be changed.

- **The link** is made on the live page (the screen button) and works until it is switched off, replaced, or a GM leaves the campaign or becomes a player.
  The code is after the `#`, so it isn't in any server's log; the page sends it in a header.
- **It counts as a player who plays nobody.** Hidden tokens, tokens in the fog, previewed maps, enemy hit points and rolls to the GM are never sent
  to it. Like for players, the map picture itself is whole and the page draws the fog over it (4.9). X-card taps never show, not even that there was one.
- **It shows** the whole map (or where "Look here" points), the initiative order with who acts and who is next, public rolls in large with a longer
  look at a natural 20 or 1, pings and measuring.
- **Dice roll over the map** before their result shows: real shapes (a d100 is two d10s, a d2 a coin), drawn by the page itself without a 3D library.
  The server decides the roll; the page works out a tumble that ends on it. Dropped dice fade, a natural 20 or 1 lights up. More than 20 dice, a fourth
  throw at the same time, and devices set to less motion show only the result.
- **Everyone has their own dice.** In Settings: twelve ready-made ones, or a style (solid, marble, metal, gem, galaxy, ember), a color and a number color.
  A roll carries the look its author has now. The patterns are painted by the browser, so there are no pictures to load or license.
- **The GM's switches:** curtain (only the campaign's name), initiative, dice, follow the turn. A handout can cover the map, whether or not players have it.
- **It looks after itself:** reconnects, keeps the TV awake where the browser can, hides the pointer.

💡 Later, if wanted: squares in real size for a TV that lies flat, the party's hit points along the bottom.

### 4.20 Nameplates & enemy groups: details

Built on `feature/token-groups`. Asked for after a session with 25 minions: the map showed only E1…E25, Small and Medium
tokens looked the same, adding stopped at 20, and the enemy list was 25 rows to hide and lock one at a time.

**Nameplates.** The small pill on each token's bottom edge, in its kind's colour, says its name: a player character's
just its name ("Nyx", in blue; its token shows its initials, not P1), the rest their code and name ("E1 · Darkling", in
red for enemies). A trailing number that only repeats the code ("Darkling 1") is left out. Characters' always show; for
the rest each person can turn names off in the map's toolbar (then the pill says the code, over a picture).
Kept in the browser. Players see the plates of the tokens they see, as they already see the names.

**Small looks smaller.** A Small token is drawn at three quarters of its square, centred. It still takes a whole square, as the
rules say, and still snaps and measures as one square. Tiny stays at half a square.

**Adding enemies.** Up to 50 at a time (was 20). They are laid out in a near-square block centred on the drop point, as far
apart as they are wide, instead of rows of five to the right.

**Enemy groups** (GM only: players see no groups)
- A token belongs to at most one group. Only enemies are grouped: characters and NPCs have their own sections.
- Adding more than one enemy at once makes a group with the name typed: "Darkling".
- On the map, select enemies and press **Group** (or Ctrl+G) to put them in a new group, named after them ("Darkling", or "Imp & Ogre" when mixed); tokens
  leave the group they were in. **Ungroup** takes the selected tokens' groups apart.
- In the Enemies section a group is one row that opens and closes: **▸ Darkling (17/25)**, alive out of all, with the group's
  HP added up. Open, it lists its tokens as before. Whether it is open is kept in the browser.
- The eye and the lock on a group's row hide or lock **every token in it**. Clicking the row selects all of them on the map, so
  they can be dragged together. The name can be changed.
- The bin on a group's row takes **every token in it** off the map, as does **Delete** in the bar for selected tokens (or the
  Delete key). Ctrl+Z puts them back, in their group.
- "Alive" is a token that isn't down (0 HP or less). A token without HP counts as alive.
- Removing a token leaves its group, and undoing the removal puts it back in. A group with no tokens left isn't shown; it is
  deleted with Ungroup or when the map is cleared.

**Data (V41):** `map_token_group` (`public_id`, map, name) and `map_token.group_id` (null: no group).

**API** (OWNER / DM)
- Tokens gain `groupId` and `groupName` (null for players).
- `POST /campaigns/{id}/maps/{mapId}/token-groups` `{tokenIds, name?}` makes a group; `PATCH …/token-groups/{groupId}`
  `{name?, hidden?, locked?}` renames it or hides or locks every token in it; `DELETE …/token-groups/{groupId}` ungroups.
- `POST …/tokens` with `count` up to 50; `POST …/tokens/restore` takes `groupId`.

**Round 2** ✅ (built on `feature/token-groups-round2`):
- **Many at once.** With two or more tokens selected (or a group's row clicked), a bar over the map damages or heals them
  all; **Saved** marks those who take half (rounded down). It also adds or takes off a condition. HP doesn't go below 0;
  healing counts from 0 and stops at max. Tokens whose HP or conditions are on a character's sheet, or that have no HP,
  are left alone and the bar says so. Ctrl+Z puts every changed token's HP and conditions back.
- **One initiative per group.** Rolling for a group rolls once. Enemies of one group with the same initiative take one
  turn: the tracker shows them as one row ("×13 Darkling (13/13)"), all of them get the turn ring, End turn goes past them
  all, and their timed conditions count down together. A token given its own initiative takes its own turn. Ties sort
  a group together, by its lowest number.
- **HP from dice.** The add form's HP takes "2d6+2", rolled for each enemy (at least 1).
- **A colour per group**, a ring around its tokens, which players see too, like painted bases. New groups take the next
  free one of eight; the group's settings change it or take it off.
- **A name for players.** An enemy, a group or a batch being added can show players another name ("Shadow 3" for
  Darkling 3); players never see the GM's. Empty shows the GM's name again.
- **Clear the fallen** takes every enemy at 0 HP off the map; Ctrl+Z puts them back, in their groups.
- **Find and sort** in the Enemies section: by code, name, the players' name, group, condition, or "bloodied", "down",
  "hidden"; sorted by number, name, lowest HP or initiative (kept in the browser). Pointing at a row or a group rings
  its tokens on the map.

**Data (V42):** `map_token_group.color`, `map_token.player_name`.

**API:** `POST …/tokens/bulk` `{tokenIds, damage?, heal?, halfIds?, addConditions?, removeConditions?}` returns the tokens
that changed. `POST …/tokens` takes `hpDice` and `playerName`; `PATCH …/tokens/{id}` and `POST …/tokens/restore` take
`playerName`; `PATCH …/token-groups/{id}` takes `color` and `playerName`. Tokens carry `groupColor` (everyone) and
`playerName` (GM only); players get the players' name as `name`.

**Left for later:** saving a group as an encounter (with 6.3); damage and conditions for characters whose sheet keeps
them, from the same bar.

**Size:** M, one branch: `feature/token-groups`.

### 4.19 Creature sizes: details

Built on `feature/token-sizes`. Before, a token had a size of 1 to 6 squares, set by hand after it was placed:
Tiny wasn't possible, the names weren't shown, and every token started at 1.

| Size | Space (5 ft squares) | On the map |
|---|---|---|
| Tiny | 2½ × 2½ ft | Half a square; four fit in one square |
| Small | 5 × 5 ft | 1 square |
| Medium | 5 × 5 ft | 1 square (the default) |
| Large | 10 × 10 ft | 2 × 2 |
| Huge | 15 × 15 ft | 3 × 3 |
| Gargantuan | 20 × 20 ft or larger | 4 × 4; the GM can go up to 6 × 6 |

- **Where it is set:** characters and NPCs get a size (default Medium) and a new token starts with it. Enemies
  get a size picker when they are added. Changing a token's size on the map changes only that token (an
  enlarge spell, for example), with a "back to normal size" button. Changing a character's or NPC's size doesn't
  touch tokens already on a map; the button then offers the new size. An enemy's normal size is the one it was
  added with.
- **Who can change it:** the GM for any token. Players set their own character's size on the character, not
  on the token.
- **Snapping:** odd sizes to the middle of a square, even sizes to a corner (as now), Tiny to a quarter of a square.
  A token that is resized lines up with its new squares at once (unless it is locked). Arrow keys move any size
  one whole square.
- **Scale:** the sizes are real distances, so tokens follow what a square of the map stands for: on a 10 ft grid
  Medium is half a square, Large one, Huge one and a half (its edges on half squares) and Gargantuan two by two.
  In metres, 1.5 m counts as 5 ft. With any other unit a square is one Medium creature.
- **Overlaps:** larger tokens are drawn first, so a small one in the same place stays on top.
- **Small screens:** tokens keep their minimum readable size when zoomed out, so Tiny may look bigger than it is.
- **Data (migration V21):** a size name on `player_character`, `npc` and `map_token`, next to the token's number
  of squares. Existing tokens: 1 → Medium, 2 → Large, 3 → Huge, 4 to 6 → Gargantuan with their squares kept.
- **Other systems:** the names are a fixed list for now. When the sheet engine (5.1) exists, a template can bring
  its own sizes, and the 5e preset fills these in.
- **Tests:** squares and snapping for each size, the migration of old tokens, a token's starting size, undo of a
  removal keeping the size, and players not being able to change a token's size.

**Size:** S to M, one branch: `feature/token-sizes`.

### 4.9 Fog of war: details

Built on `feature/fog-of-war`. The **Fog of war** button above the map (owner and DMs) turns a map's fog on and opens its tools.

- **Per map, off until a GM turns it on.** Existing maps stay fully visible. New fog covers the whole map; turning it off keeps what was
  revealed for the next time. It can be prepared while the map isn't shown.
- **Tools:** reveal or hide with a rectangle or a round brush of any size, reveal all, hide all. With a grid that snaps, a
  rectangle covers every square it touches; maps without a grid work the same without that. Every change counts at once for everyone;
  Ctrl+Z doesn't undo it, since players have already seen it.
- **GMs see through it.** Players get an opaque cover, under the grid's lines and the tokens.
- **Tokens:** a token is in the fog when its middle is. Players don't get such tokens, other party members' included. The one exception is a
  player's own character: they always see it and may move it, also in the dark, but the fog around it stays. Nothing is revealed by
  walking (that is 4.15). A token that moves into the light, or whose place is revealed, appears; one that goes into the fog disappears.
  "Hidden" still hides a token anywhere, also from its own player.
- **What else could tell** is kept on the server too: initiative and scores of tokens in the fog (players see "someone" acting, unless it is
  their own turn), the chat line for such a character's initiative roll, and a GM's ping or measurement that starts or ends in the fog,
  which only GMs get (their ping says so). A player's own ping or measurement goes to the table as before: they know only of
  darkness there. Asking for a token in the fog by its id answers "not found". The party view holds only a player's own characters and says
  nothing of the map. "Look here" moves everyone's view wherever the GM points it.
- **The picture is not protected.** A player's browser downloads the whole map image and covers the hidden parts, so someone who opens the
  browser's developer tools can look at it. Cutting it up on the server would mean a new picture of several megabytes for every player
  after each stroke, and a new library for WebP. For a real secret, use a separate map.
- **Data (V27):** `campaign_map` + fog_enabled, fog_revealed (a bitmap, 512 cells along the longer side, whatever the grid) and
  fog_version, so that pages keep the newest of two copies.
- **Tests:** the bitmap and its shapes on both sides, and over HTTP every path above as GM, as the token's player and as another player.

### 4.10 Drawing on the map: details

Built on `feature/map-drawing`. The pencil in the live page's top bar (shortcut D) opens the tools: pen, highlighter, line, arrow, rectangle, circle, text and eraser (E).

- **Colors:** twelve and any other. Everyone starts with a steady one of their own; a letter on a color tells who else draws in it. Color and size are remembered in the browser.
- **Who may what:** GMs draw on every map, players on the one the table sees. The eraser cuts away what is under it: a GM's takes everyone's (or "only mine"), a player's only what they drew themselves. It goes by who drew it, not by the color. A text goes as a whole. "Erase all mine" for everyone; a GM can also erase one person's or everything.
- **Undo and redo** (Ctrl+Z, Ctrl+Y while the tools are open) are each person's own, for 50 steps a map, also after a reload, and bring back what was erased or cleared. What someone else changed since is left alone.
- **GM extras:** draw for the GMs alone (dashed) and show it to the players later; stop players from drawing, for the whole campaign (they can still erase their own).
- **Fog:** players and the table screen get only the parts of a GM's drawing that are in the light, and the rest as it is revealed; a text once all of it is. A player's drawing goes to everyone whole.
- **How it is kept:** every shape is saved as lines (and an area when filled), so an eraser can cut anything. The server does the cutting (`DrawingGeometry`), so everyone sees the same.
- **Limits:** 1,500 drawings on a map, 400 a player, 1,000 points each.
- **Not part of it:** moving or recoloring a drawing, and drawings in a campaign's export or template.

### 4.11 Custom token images: details

Built on `feature/token-images`. A round picture on the character and NPC cards and in the live page's left panel: press it to choose one, or the
cross beside it to take it away.

- **Where a picture belongs:** to the **character** or the **NPC**, so every token of it shows it, on every map. An **enemy** token has its own.
  "Same picture for every Goblin here" gives all enemies of that name on the map one picture together (they share one file). Enemies added later start
  without one.
- **Who sets it:** a character's, the player who plays it and the GMs; an NPC's and an enemy's, the GMs.
- **What can be used:** PNG, JPEG or WebP of up to 20 MB. The page makes it at most 512 pixels long before sending it, which also leaves out where
  and when a photo was taken. The server takes at most 2 MB and 1024 × 1024, and looks at the bytes, not at the file's name.
- **On the map:** the middle of the picture fills the circle. The code (P1, E3) is on a label in the group's colour, never smaller than 9 pixels on screen, and
  the border keeps the group's colour. Bloodied: the dark red border and dot as before, and a red edge over the picture. Down: grey and crossed out. Conditions,
  lock, hidden, selected and acting now are drawn as before, over or around it. Without a picture, or while it loads, it is the plain circle.
- **Secrets:** a token's picture is loaded through the token, and only by who may see that token now: one that is hidden, in the fog of war (except for its
  own player) or on a map that isn't shown answers exactly like one that doesn't exist, and players aren't told when it changes. A GM-only NPC's picture can't be
  loaded through the NPC, but a GM who shows its token shows its picture too, as with its name. The server never sends the file's name or where it is stored.
- **Live and cached:** setting or removing one sends the tokens again to everyone who sees them. A picture never changes: a new one gets a new id, so
  browsers keep them (privately, 7 days), and a page loads a picture that several tokens share only once.
- **When files are deleted:** a character's or NPC's when it is replaced, removed, or the character or NPC is deleted; enemies' with their map; all of them with the
  campaign. When the last enemy with a picture is removed or gets another one, the file is kept for a day, so the GM's undo brings the token back with it;
  an hourly job deletes what is left.
- **Not part of it:** choosing which part of the picture shows, a picture library, and custom colours.
- **Data (V28):** `token_image`, and an `image_id` on `player_character`, `npc` and `map_token` (enemies only).
- **Tests:** over HTTP, who may set and load one, every way above in which a player could learn of one, the events, and when files go; on the page, the size
  it is sent in, the shared loading and the enemies of one name.

### 4.12 Handouts: details

Built on `feature/handouts`. A letter, a wanted poster, a riddle: the **Handouts** button at the top of the live page, and the Handouts panel on the campaign page.

- **What one is:** a title with a text (up to 10,000 characters), a picture, or both. GMs (owner and DMs) make, change and delete them, also between sessions.
- **Who has it:** nobody at first. A GM then shows it to **everyone** (also players who join later) or to **chosen players**, can change that at any time, and can take it back.
  It opens by itself on the live page of the players who are new to it. **Show again** opens it for all who have it. It never opens for other GMs.
- **Afterwards** it stays in the players' handouts, newest first, on both pages. Ones they haven't opened are marked "New"; which those are is remembered in their
  browser, not on the server.
- **Changes** reach those who have it at once. One that is taken back or deleted closes on their screen and is gone from the list. They have seen it, of course, and
  their browser may keep the picture for a while.
- **Secrets:** a handout a player doesn't have answers exactly like one that doesn't exist, its picture too, and nothing is sent to them when it is made, changed, shown to
  someone else or deleted. One who has it learns whether everyone does, but not who else. When it was made is for GMs only.
- **Leaving:** a player who leaves the campaign loses the ones they were chosen for, and doesn't get them back by joining again.
- **Pictures:** the page makes them at most 2560 pixels long before sending, so handwriting stays readable (press the picture for its real size), and where and when a photo was taken
  is left out. The server takes PNG, JPEG or WebP of at most 15 MB and 4096 × 4096, by their bytes. A new picture gets a new id; the old file is deleted with the change, the
  handout or the campaign.
- **Not part of it:** formatted text, several pictures in one handout, folders, search, and telling players who are elsewhere (that is 7.2).
- **Data (V29):** `handout` and `handout_reader` (the chosen players).
- **Tests:** over HTTP, who may make, show and read them, every way above in which a player could learn of one, the events, and when files go; on the page, who has it in words and what
  counts as new.

### 4.13 Safety tools: details

Built on `feature/safety-tools`. Two buttons on the live page, the **X** (X-card) and the shield (lines and veils), and the Lines and veils panel on the campaign page.

- **Lines and veils:** a line is never part of the game; a veil may happen, but off-screen. Every member reads the same list, also between sessions, and every member may
  add to it (up to 200 characters each, 100 in all). Changes show at once. Only GMs change and delete them.
- **Nobody learns who added one**, the GM included. The author and the time aren't stored, the list is in alphabetical order, and players can't change or delete
  one, not even the one who added it: an exception for them would give them away. The form says all this.
- **X-card:** the X opens a small window that explains it; a second press taps it (so a slip doesn't). Every GM then gets a notice over whatever they have open, on the live page and on the campaign
  page: someone tapped the X-card; pause, and don't ask who or why. It needs a running session, like the live view itself.
- **No tap is lost:** it waits for a GM who is offline or loads the page again, until one of them closes it. If another comes in meanwhile, that one stays.
- **Who tapped stays secret:**
  - The code that handles a tap is given the campaign, not the person, so it can't pass them on.
  - The GMs get an event with a random id and nothing else, all of them, also a GM who tapped. The answer to the tap is the same for everyone.
  - Only that random id is stored, until it is closed: no name, time or count, and nothing in the chat log or recap.
  - There is **no rate limit**: one per person would be a record of who tapped, and one per table would tell the next person that someone else just did.
  - Server logs hold nothing about it. The debug line for an expired sign-in no longer names the page. Keep it that way: an access log (also a proxy's, X.14) with user names or
    addresses must leave out `/live/x-card` and `/safety`.
- **Players aren't told that it was tapped.** The GM decides what to say. The tapper's window just closes, so a shared screen shows nothing.
- **What it can't hide:** with a single player the GM can guess, and the window says so. A GM who shares their screen shows the notice.
- **Not part of it:** ready-made lists of topics, other cards (pause, rewind), and accepting the list: that is session zero (7.9), which can show `/safety` as it is.
- **Data (V30):** `safety_topic`, and `x_card_tap` on `live_session`.
- **Tests:** over HTTP, that the event, the answer, the database, the log and what players load are the same whoever taps; that a tap waits for a GM; and who may do what with lines and veils.

### 4.14 Session chat log & recap: details

Built on `feature/session-chat-log`. A session log entry that was played live has a **Chat log** button.

- **What it shows:** chat, rolls (with their dice and, from a sheet, what the result means) and notes, drawn as at the live table. An entry
  played on several evenings is one log, with the date above each. The newest 100 messages load first; "Show earlier messages" loads more.
- **Who reads what:** the same rule as at the live table, checked in the same query on the server. Rolls and messages to the GM are read by the GMs
  and whoever sent them, whispers by the two people, rolls and notes to oneself by the author only, not even the GM. The role that counts is
  the reader's role today. A GM-only entry hides its whole log from players.
- **While the session runs** the open log and the summary on the campaign page follow along.
- **Draft summary from public notes** (GMs, in the entry's form): a sentence for each `/pubnote` line, with the results of inline rolls, and a
  paragraph for each evening, without names. It only fills the form: the GM edits and saves it, and text that is already there is replaced only
  after asking.
- **No lost notes:** `/pubnote` and `/dmnote` still add their line to the entry at once. Lines added while a GM has the form open are kept after
  the edited text when saving, and two notes at the same moment don't replace each other.
- **Data:** no migration; the messages were already stored. Deleting an entry deletes its log, and the question before it says so.
- **Tests:** who reads what (both GMs, the author, the recipient, another player, a stranger, another campaign), pages, several evenings, sheet rolls
  with their outcome, the draft, and notes added while editing.

## Phase 5: Characters (system-agnostic sheets)

The sheet is not hard-wired to one game. A **sheet template** describes the fields, sections, formulas
and rolls of a game system; a character stores its template and its values. MythKeeper ships
**presets** (ready-made templates), starting with a 5th Edition fantasy preset, and users can build
**custom** templates.

**How templates work**
- **Field types:** number, text, long text, checkbox, ability score (with its modifier), skill (with a
  proficiency level), resource (current / max, e.g. HP, spell slots, stress), track (a row of boxes,
  e.g. death saves, harm), list or table (attacks, inventory, spells), and a calculated value.
- **Formulas:** calculated fields and rolls can use other fields, e.g. `1d20 + @dex_mod + @prof` or
  `@level * 2`. Clicking a rollable field rolls into the live chat.
- **Roles:** a template marks which of its fields play common parts, so the rest of the app works
  with any system: `hp` (shown on the character's tokens), `defense` (AC or its equivalent), `initiative` (the roll the
  initiative tracker uses), `speed`, `conditions`, and a short `summary` line for the GM's party view.
- **Versions:** a template has a version; a character keeps working when its template changes, and new
  fields start empty.

| # | Feature | Notes |
|---|---|---|
| 5.0 | ✅ **Claimable characters** | The GM prepares characters and players who joined claim one. The claimer and the GM can edit and release it; a player acts only through the character they claimed. Doesn't need the sheet engine. See the details below |
| 5.1 | ✅ **Sheet engine** | Templates (JSON, validated on the server), characters store `template_id` and `values` (JSON), formulas evaluated on the server and in the page, roles. Existing characters get a "Basic" template holding today's fields (race, class, level, description), so nothing is lost. See the details below |
| 5.2 | ✅ **5th Edition fantasy preset** | Abilities and modifiers, saves, skills with proficiency and expertise, AC, HP with temporary HP, hit dice, speed, initiative, passive scores, attacks, spell slots and spell list, features, inventory, currency, death saves, conditions, inspiration, rests. Uses game terms and mechanics only (see the note on rights below). A character's template is chosen when it is made, and can be changed. See the details below |
| 5.3 | ✅ **Click to roll** | Rollable fields roll into the live chat with the roll mode and advantage toggles; damage after an attack; crits double damage dice where the preset says so. The initiative tracker rolls what the sheet says. See the details below |
| 5.4 | ✅ **Play tracking** | Resources and tracks used and recovered during play, straight on the sheet; rests defined by the template (5e: short and long rest); hit dice and death saves count themselves. See the details below |
| 5.5 | ✅ **Token link & party view** | A token uses the `hp` and conditions of its character; the GM's party view shows `defense`, `hp`, `summary` and conditions for every character, whatever the system, with damage, conditions and rests for the whole party. See the details below |
| 5.6 | ✅ **Review of other systems** | Eight systems compared with the engine: what fits, what is missing, dice, rights, and the order of the next presets. See [the overview](systems/README.md), with a document per system |
| 5.7 | **More presets** | In this order, each on its own branch with the engine parts it needs (named in [the overview](systems/README.md)): 2d6 moves (Dungeon World), ranked d20 fantasy (Pathfinder 2e style), percentile investigation (Call of Cthulhu style), Fate, heist crew (Blades in the Dark style). After 5.8, if wanted: Daggerheart (only with its publisher's written approval), Savage Worlds style, d10 pools (World of Darkness style) |
| 5.8 | **Custom sheet builder** | Copy a preset or start blank; add sections and fields; preview while editing; share a template within a campaign. Built-in help explains each field type by comparing it with the 5e preset ("a *track* is like 5e death saves", "a *resource* is like HP or spell slots") |
| 5.9 | **Level-up & history** | A change log of the sheet; level-up steps defined by the template where the system has levels |
| 5.10 | 💡 Sheet sharing, print & export | Read-only share link, print or PDF (with 7.8), export and import templates as JSON |
| 5.11 | ✅ **Sheet beside the map** | A character's sheet open next to the map on the live page: roll, count and edit without leaving the table. On `feature/sheet-beside-map` |
| 5.12 | ✅ **Import from a PDF** | A filled character sheet PDF (the official layout, as D&D Beyond exports it) fills the 5th Edition sheet, read in the browser. On `feature/pdf-import` |

### 5.0 Claimable characters: details

**Goal.** The GM (OWNER or DM) can build the party ahead of time, for pregenerated one-shots,
new players or a hand-over between players, and each player picks one. Once claimed, the character
belongs to that player for play, while the GM keeps control.

**Rules**

| Who | Unclaimed character | Character claimed by me | Character claimed by someone else |
|---|---|---|---|
| OWNER / DM | Create, edit, delete, assign to a member | Edit, release, reassign, delete | Edit, release, reassign, delete |
| PLAYER | View, claim | View, edit, release | View the public view only |

- Only members of the campaign can claim (they joined with an invite). A claim needs no GM approval
  unless the GM turns on **"GM approves claims"**. Then a claim is a request the GM accepts or declines.
- **One character per player per campaign** by default. The GM can raise the limit in the campaign
  settings (for example, for a player running a sidekick).
- "Remove" a claimed character means **release** it: it goes back to the unclaimed pool with its
  edits kept. Only the claimer and the GM can release it. **Deleting** it stays with the GM, so a player
  can't destroy a character the GM prepared. A character a player made themselves can still be
  deleted by that player, as now.
- The GM can **reserve** an unclaimed character for one member, so only that player can claim it. The
  GM can also **assign** it directly, which needs no claim.
- The GM can **lock claims** for the campaign, so the roster doesn't change in the middle of an arc.
- When a member leaves or is removed, their claimed characters are released, not deleted.
- A **"Players may create their own characters"** campaign setting is on by default, which keeps
  today's behaviour. When it is off, players can only claim characters the GM made.
- Two players claiming at the same moment: the first wins and the second gets a clear 409 message
  ("Already claimed by Ana"). The update only succeeds while the character is still unclaimed.

**"Players only interact with the character they claimed"** applies everywhere:
- **Character pages:** players can edit only their own character. Others show the public view (name,
  portrait, summary), without GM notes or private fields.
- **Live tabletop:** a player can move only their own character's token and can only speak as their
  own character. Rolls from the sheet (5.3) come only from their own sheet. The GM keeps full control.
- **Party view and initiative** (4.3, 5.5) list every party character. A player controls only their own.

**Data (V17)**
- `player_character.owner_id` becomes nullable; `NULL` means unclaimed.
- New columns: `created_by_id` (filled from `owner_id` for existing rows), `claimed_at`,
  `reserved_for_id` and `claim_requested_by_id` (nullable). The status (`UNCLAIMED` / `PENDING` /
  `CLAIMED`) is worked out from these, so it can't disagree with them.
- Campaign settings: `max_characters_per_player` (default 1), `claims_locked`, `claims_need_approval`
  and `players_create_characters` (default true).
- Existing characters stay claimed by their current owner, so nothing changes for current campaigns.
  Where a player already has several, the campaign's limit starts at that number.

**API**
- `POST /campaigns/{id}/characters`: the GM may leave out the owner, which creates the character unclaimed.
- `POST /campaigns/{id}/characters/{cid}/claim` returns 200, or 409 if it is taken, locked or over the
  limit. With approval on, it returns 202 Pending.
- `POST .../{cid}/release`, for the claimer or the GM.
- `PUT .../{cid}/owner {username | null}`, for the GM only: assign, reassign or unassign.
- `PUT .../{cid}/reservation {username | null}`, for the GM only.
- `GET` / `PUT .../characters/settings`: read by members, changed by the GM.
- `POST .../{cid}/claim/approve` and `.../claim/decline`, for the GM.
- The responses add `claimStatus`, `claimable`, `reservedFor`, `canRelease` and `canDelete` next to `editable`, so
  the page doesn't repeat the permission rules.

**App**
- The campaign's Characters tab is split into **Mine**, **Available to claim** and **Party**. Each card
  has a Claim button (with a confirmation) and an "Unclaimed" or "Reserved for…" badge.
- The GM's "Add Character" makes an unclaimed character (or one for a member). The GM also gets assign,
  reserve and release controls on each card, plus "Claim Settings".
- My Characters lists claimed characters. The dashboard tells a player "pick your character" when they
  have none and there are characters to claim.
- In the live session, claiming or releasing posts a system line in chat ("Ana claimed Thorin").

**Tests:** the permission matrix above as unit tests, a race test with two claims at once, the limit,
locks and reservations, the release when a member leaves, and the tabletop's token and speak-as
checks. On the frontend: badges and buttons follow the response flags.

**Size:** M, one branch: `feature/claimable-characters`.

### 5.1 Sheet engine: details

Built on `feature/sheet-engine`. The engine reads a template and knows nothing about any game. The only template
it ships with is **Basic** (race, class, level and description); 5.2 adds the 5th Edition one and the choice between them.

**Template format.** JSON, checked by the server. Names are in capitals, as elsewhere in the API; unknown properties are refused.

```json
{
  "sections": [
    { "key": "main", "label": "Main", "fields": [
      { "key": "level", "type": "NUMBER", "label": "Level", "profile": "LEVEL", "min": 1, "max": 30 },
      { "key": "prof", "type": "CALCULATED", "label": "Proficiency", "formula": "2 + floor((@level - 1) / 4)" },
      { "key": "dex", "type": "ABILITY", "label": "Dexterity", "default": 10, "modifier": "floor((@dex - 10) / 2)" },
      { "key": "stealth", "type": "SKILL", "label": "Stealth", "base": "@dex_mod", "ranks": "standard" },
      { "key": "hp", "type": "RESOURCE", "label": "Hit points", "maxFormula": "@level * 8" },
      { "key": "deaths", "type": "TRACK", "label": "Failures", "boxes": 3 },
      { "key": "gear", "type": "LIST", "label": "Gear", "columns": [
        { "key": "item", "label": "Item", "type": "TEXT" }, { "key": "qty", "label": "Qty", "type": "NUMBER" } ] }
    ] }
  ],
  "ranks": { "standard": [ { "key": "none", "label": "Untrained" }, { "key": "prof", "label": "Proficient", "bonus": "@prof" } ] },
  "roles": { "hp": "hp", "initiative": "1d20 + @dex_mod", "summary": "Level {level} · {race} {class}" }
}
```

| Type | What the character stores | What formulas can use |
|---|---|---|
| `NUMBER` (`min`, `max`, `decimals`) | A number, whole unless `decimals` | `@key` |
| `TEXT`, `LONG_TEXT` | Up to 200 / 20,000 characters | – |
| `CHECKBOX` | true / false | `@key` (1 or 0) |
| `ABILITY` (`min`, `max`, `modifier`) | The score | `@key`, `@key_mod` |
| `SKILL` (`base`, `ranks`) | The key of a rank; empty is the first one | `@key` (base + the rank's bonus) |
| `RESOURCE` (`min`, `maxFormula`) | `{current, max}`; only `current` with a `maxFormula` | `@key`, `@key_max` |
| `TRACK` (`boxes`, 1 to 30) | How many boxes are ticked | `@key` |
| `LIST` (`columns`: text, long text, number, checkbox) | Up to 200 rows | – |
| `CALCULATED` (`formula`) | Nothing | `@key` |

- **Every field** has a `key` (small letters, digits, `_`; unique in the template, also against `_mod` and `_max`
  names), a `label`, and may be `public`. An empty field counts as its `default`, or 0, in formulas.
- **Profile fields.** `"profile": "RACE" | "CLASS" | "LEVEL" | "DESCRIPTION"` ties a field to what every
  character has always had. Its value stays in that column, so it is kept in one place: the quick edit form, the search
  and the sheet all show the same thing, and a change of template can't lose it.
- **Formulas:** numbers, `@names`, `+ - * /`, brackets, comparisons (1 or 0) and `floor ceil round abs min max if`.
  A small parser on the server and one in the page, never `eval`; both run the same cases from
  `backend/src/test/resources/sheet/`. Limits: 500 characters, 200 parts, 40 levels of brackets. A field that depends on
  itself, directly or not, makes the template invalid, and the message names the circle. Dividing by zero shows
  "–" in that field and in those that use it, without breaking the rest.
- **Roles**, all optional: `hp` (a resource), `defense` (a number), `speed` (a number or text), `initiative` (dice,
  numbers and `@names` joined by + and -; 5.3 rolls it) and `summary` (text with `{names}`; a part between
  "·" whose names are all empty is left out).
- **Versions.** Values are read against the template as it is now: a new field is empty, a removed field's value
  stays stored but isn't shown, and a value that no longer fits reads as empty. A page that still has the old version
  can't save (409, reload).

**Who sees and edits it** (the 5.0 rules)

| | GM | The character's player | Unclaimed: any member | Another player |
|---|---|---|---|---|
| View | Everything | Everything | Everything (to choose one) | Name, summary, profile and `public` fields |
| Edit | ✅ | ✅ | ❌ | ❌ |

The server leaves the other fields out of the answer, template included. Race, class, level and description stay visible to the
party, as before.

**Data (V22)**
- `sheet_template`: `public_id`, `template_key` (unique), `name`, `version`, `definition` (JSONB). A new or changed
  preset is a migration that writes its row and raises its version.
- `player_character`: `sheet_template_id` (existing characters get Basic) and `sheet_values` (JSONB, `{}`). The old
  columns are untouched.

**API**
- `GET /campaigns/{id}/characters/{cid}/sheet`: the template, `values`, `computed` (every calculated name; null when it
  can't be worked out), `editable` and `partial` (the public view).
- `PATCH` the same: `{templateId, templateVersion, values}` with only the changed fields; null empties one. So two
  people editing different fields don't undo each other. One bad value → 400 and nothing is saved.
- Characters in other answers gain `summary`.

**App:** `/c/{campaign}/{name}/characters/{id}/sheet`, opened from a character's card. Calculated values follow
while editing; only changes are sent.

**Left for later:** choosing a template (5.2), rolling (5.3), ticking resources and tracks during play (5.4), the roles on
tokens and in the party view (5.5), templates made by users (5.8), and a template's own creature sizes.

**Tests:** template checks, the shared formula and sheet cases on both sides, who sees and edits what, the migration of old
characters, and templates changing under a character.

**Size:** L, one branch: `feature/sheet-engine`.

### 5.2 5th Edition preset: details

Built on `feature/5e-preset`: the template **5th Edition fantasy**, and the choice of a character's template.

**What the sheet holds.** Field names and formulas only, no rules text (see the note on rights). It fits both the 2014 and the
2024 rules, as it names no class, species or spell.

| Section | Fields |
|---|---|
| Profile | Race, class, level (profile), subclass*, background, alignment, experience, proficiency bonus, inspiration |
| Abilities | The six scores with their modifiers |
| Saving throws | Six, proficient or not, and a bonus to all of them |
| Skills | Eighteen: untrained, half, proficient, expertise. Passive Perception, Investigation and Insight, with a bonus to all three |
| Combat | AC, initiative, speed, other speeds, hit points, temporary hit points, hit dice left, hit die, death saves, exhaustion, conditions*, concentration; what AC and initiative are made of |
| Attacks | A list: name, to hit, damage, type, range, notes |
| Spellcasting | Ability, save DC, spell attack, a bonus to each |
| Spell slots and spells | Slots of levels 1 to 9 and pact slots (left / maximum); spells with level, prepared, casting time, range, components, duration, concentration, ritual, notes |
| Features and proficiencies | Features with uses left, maximum and what recovers them; proficiencies, languages, senses, resistances |
| Inventory | Items with number, weight, equipped, attuned; five coins and their total in gold; carrying capacity |
| Story | Description (profile), personality, notes |

\* public: other players see it, next to the profile. Everything else is for the character's player and the GM.

- **AC** = armor (10 without) + Dexterity, up to the armor's limit, + shield + other. A limit of 0 (heavy armor) also leaves out a
  negative modifier. Anything else that adds to it, such as Wisdom without armor, goes in "other".
- **The proficiency bonus** stops at +6 (level 17), although a level can go to 30.
- **Typed by hand**, because the sheet knows no classes: the maximum of hit points and spell slots, features and their uses,
  attack bonuses. Hit dice are one count (the maximum is the level); a multiclass character writes the dice as text.
- **Spellcasting ability** is a `SKILL` whose ranks are the abilities. Its first rank, "None", divides by zero on purpose, so the
  DC and the attack show "–" for someone who casts nothing.
- **Roles:** `hp`, `defense` (AC), `speed`, `initiative` (`1d20 + @initiative`) and `summary` (as Basic: the party reads it).

**Rests.** 5.2 stores what a rest gives back: hit points, hit dice, slots, the uses of features (with a "Recovers" column), exhaustion
and death saves, all editable by hand. 5.4 adds the buttons and lets a template say what each rest recovers. So the template has
no `rests` yet, and a migration of 5.4 adds them.

**Two small additions to the engine** (server check and page; neither changes a calculation)
- `"signed": true` on a `NUMBER`, a `CALCULATED` or a number column: shown as "+3".
- `"suggestions": [...]` on a `TEXT` or a text column: offered while typing, never forced. Up to 50. The conditions and damage types use it.
- While reading, an empty number with a `default` shows that default, as the formulas count it (speed 30).

**Choosing a template**
- **New character:** "Character sheet" in the form; Basic unless changed. Whoever may create a character chooses.
- **Existing character:** "Change sheet" on the sheet page, for those who may edit it: its player and the GM.
- **Nothing is lost by a switch.** Each template keeps its own values: those of the old one are put away and come back when
  the character returns to it. Fields aren't carried over by name, as the same name may mean something else in another game. The
  profile (race, class, level, description) is on the character itself, so it shows on every sheet. The page says so before switching.
- A page still open on the old template can't save into the new one: 409, as with a new version.

**Data (V23):** the template's row (`template_key` `fifth-edition`) and `player_character.other_sheet_values` (JSONB, `{}`):
the values of the templates it used before, by template key.

**API**
- `GET /campaigns/{id}/sheet-templates`: `[{id, name}]`, for any member. Under the campaign because 5.8 shares templates within one.
- `PUT /campaigns/{id}/characters/{cid}/sheet/template` `{templateId}`: answers with the new sheet. The same one again changes nothing.
- `POST /campaigns/{id}/characters` takes an optional `sheetTemplateId`.

**Licence.** The preset copies nothing from the 5e SRD. Should SRD text ever be added (6.1), its CC-BY-4.0 attribution has to
be shown with it, and on the legal page (X.18); take the wording from the SRD itself.

**Left for later:** rolling (5.3), rests and ticking things off without "Edit sheet" (5.4), the hp and conditions of tokens (5.5), a bonus per
skill, and adding up a list's column (the weight carried).

**Tests:** the template run through shared cases on both sides (`fifth-edition-cases.json`; the page reads the template out of the
migration), who may choose and switch, values put away and brought back, the migration.

**Size:** M, one branch: `feature/5e-preset`.

### 5.3 Click to roll: details

Built on `feature/click-to-roll`. A value of the sheet that can be rolled has a die button; a click rolls it into the live chat as that
character. The template says what can be rolled, so nothing here knows 5th Edition.

**In a template** (all optional)

```json
{ "key": "dex_save", "type": "SKILL", "label": "Dexterity", "base": "@dex_mod", "ranks": "save",
  "roll": { "dice": "1d20 + @dex_save", "label": "Dexterity save" } }

{ "key": "attacks", "type": "LIST", "label": "Attacks", "columns": [
  { "key": "name", "type": "TEXT", "label": "Name" },
  { "key": "to_hit", "type": "NUMBER", "label": "To hit",
    "roll": { "dice": "1d20 + @row.to_hit", "label": "{name} · Attack", "damage": "damage" } },
  { "key": "damage", "type": "TEXT", "label": "Damage", "roll": { "dice": "@row.damage", "label": "{name} · Damage" } } ] }

"rolls": { "advantage": 20, "critical": { "from": 20, "damage": "DOUBLE_DICE" } }
```

- **`roll`** on a `NUMBER`, `ABILITY`, `SKILL`, `CALCULATED` or `TRACK` field, or on a `NUMBER` or `TEXT` column. `dice` is written like the
  `initiative` role: dice, numbers and `@names` joined by + and -. In a list, `@row.column` is a number of the same row.
- **A text column is dice the player typed** ("1d8+3"). Its `dice` is `@row.` and its own key, nothing else. Text that isn't dice has no button.
- **`label`** is what the chat shows (without it, the field's label). In a list it can hold `{columns}`; a part between "·" whose columns are all
  empty is left out, as in the summary.
- **`damage`** on a column names the column of the damage that follows, so an attack offers it next.
- **`rolls.advantage`**: the die that advantage and disadvantage roll twice, keeping the highest or lowest. Only a single one of that die changes.
  A template without it has no such buttons.
- **`rolls.critical`**: a kept die of the attack's first dice that shows `from` or more is a critical hit, and `damage` says what that does.
  `DOUBLE_DICE` doubles the number of dice, not the numbers added. Other rules come with the games that need them (5.7). Without `critical`, no critical
  damage is offered.
- A fraction is rounded down, a 0 is left out ("1d20"), and a value without a result ("–") or an empty cell can't be rolled.

**The server rolls.** The page sends which field, the roll mode, advantage or not and critical or not, never dice or numbers. The server reads
the saved sheet, works out the dice and rolls them with the `DiceRoller` of the chat. For a row of a list the page sends the row it
shows; the server looks for the same row in the saved list and rolls that one. If it is gone or changed → 409, so a row that moved can't
roll the wrong attack.

**Critical damage is a choice**, like advantage: some characters crit on a 19, and some hits always are. The server says whether the attack was a
critical; the page then puts "Critical damage" first. The chat always names it ("Longsword · Damage · Critical hit").

**Who rolls** (checked on the server)

| | GM | The character's player | Anyone else, unclaimed characters included |
|---|---|---|---|
| Roll from the sheet | ✅ any | ✅ | ❌ 403 |

The message has the character's name and, in small print, who rolled, so a GM's roll for a player's character is recognizable. Who reads
it follows the roll mode, as with `/roll`, `/gmroll` and `/selfroll`. The page uses the same remembered mode as the dice tray; Shift-click rolls to the GM.

**When no session is live** rolling has nowhere to go: the sheet has no die buttons, and tells those who could roll that they appear while a live
session runs. The server answers 409. For those who could roll, the page listens to the campaign's live events, so the buttons come and go with the
session, and the sheet follows changes made elsewhere (not while it is being edited). While editing there are no buttons either: rolls use what is saved.

**Initiative.** The sheet's initiative rolls into the chat only. The initiative tracker uses the `initiative` role: with its dice box left empty, a
character's token rolls its sheet's dice and everyone else 1d20.

**API:** `POST /campaigns/{id}/characters/{cid}/sheet/rolls` `{templateId, templateVersion, field, column?, row?, mode, edge, critical}`
(`mode`: `EVERYONE`, `GM`, `SELF`; `edge`: `NONE`, `ADVANTAGE`, `DISADVANTAGE`) → `{message, critical}`.

**Data (V24):** version 2 of the 5th Edition template, with its rolls: ability checks, saves, skills, initiative, death saves, spell attack, attacks
and their damage. No value of a character changes.

**Left for later:** counting death saves and spending hit dice (5.4), the sheet beside the map on the live page, damage taken off a token (5.5),
dice of other games (5.7).

**Tests:** template checks and dice in both suites, who may roll and who reads it, a changed row, criticals, initiative from the sheet.

**Size:** M, one branch: `feature/click-to-roll`.

### 5.4 Play tracking: details

Built on `feature/play-tracking`. What goes up and down during play is changed straight on the sheet, without "Edit sheet", and a rest gives back
what the template says. Nothing here knows 5th Edition.

**In a template** (all optional)

```json
{ "key": "hp", "type": "RESOURCE", "label": "Hit points", "min": 0, "buffer": "temp_hp",
  "amounts": { "lose": "Damage", "gain": "Heal" }, "clears": ["death_successes", "death_failures"] }
{ "key": "temp_hp", "type": "NUMBER", "label": "Temporary hit points", "min": 0, "play": true }

{ "key": "hit_dice", "type": "RESOURCE", "label": "Hit dice left", "maxFormula": "@level",
  "roll": { "dice": "@die + @con_mod", "die": "hit_die", "label": "Hit die", "anytime": true, "when": "@hit_dice > 0",
    "outcomes": [ { "effects": [ { "field": "hit_dice", "change": "-1" }, { "field": "hp", "change": "max(1, @total)" } ] } ] } }

{ "key": "features", "type": "LIST", "label": "Features", "columns": [
  { "key": "left", "type": "NUMBER", "label": "Uses left", "play": true, "maxColumn": "max" }, ... ] }

"rests": [ { "key": "long", "label": "Long rest", "rolls": ["hit_dice"], "recover": [
  { "field": "hp" },
  { "field": "temp_hp", "to": "0" },
  { "field": "exhaustion", "change": "-1" },
  { "field": "features", "column": "left", "where": "recovers", "is": ["Short rest", "Long rest"] } ] } ]
```

- **What can be changed in play:** every `RESOURCE` and `TRACK`, and what is marked `play`: a `NUMBER`, `TEXT` or `CHECKBOX` field (set to something
  else), a `LIST` (rows are added and removed) and a `NUMBER` column (one up or down).
- **`buffer`** on a resource: the number that losses come out of first. **`amounts`**: type an amount and choose one of two buttons with these names;
  without it, − and + change it by one. **`clears`**: tracks emptied when the resource rises from its minimum.
- **A resource stops** at its minimum and maximum. One without a maximum has no upper stop, and one already above its maximum isn't pulled down.
- **`maxColumn`**: the column of the same row that holds the most this one can be.
- **An effect** (`recover` of a rest, `effects` of a roll) names a field and what happens to it: `to` or `change`, both formulas; with neither it goes up to its maximum.
  In a list it names a `column`, and `where` / `is` choose the rows (capital letters don't matter).

**Rolls that change the sheet.** A `roll` of 5.3 can have:
- **`when`**: a formula; while it gives 0 there is nothing to roll, so the button is away and the server answers 409.
- **`outcomes`**: the first one whose `when` isn't 0, or that has none, happens: its `text` goes with the roll into the chat, and its `effects` happen on the sheet. These
  formulas can also use `@total` and `@natural` (the kept die of the first dice).
- **`die`**: the text field that says which dice the character has ("d8", or "d8 and d10"); `@die` in `dice` is one of them, and with several the player picks.
- **`anytime`**: can be rolled without a live session too; the result is then only on the sheet.

**Two people, one sheet.** Counting sends how much to add or take ("−7"), never the new number, and the server works it out on the saved sheet, one request
after the other: two hits at the same moment both count. If there is nothing left to take → 409, so the last spell slot can't be used twice. Setting a text,
number or checkbox also sends what the page showed, and a row is found by what it held: if someone else changed it → 409, nothing happens and the page shows it as it is now.
**"Edit sheet" is now as careful:** it sends what the fields held when they were read (`shown`). A field that someone else has changed since → 409, naming it;
what was typed stays, and saving again keeps it. Current and maximum of a resource are compared apart, so a new maximum and damage don't get in each other's way.

**Rests.** A button per rest at the top of the sheet. It first asks the server what would be recovered and lists it ("Hit points 12 → 40"); each line can be unticked, for
example when the GM says so. Applying sends the list as shown: if the sheet has changed meanwhile → 409 and the new list. The page offers the rolls named in `rolls` there too.

**Without a live session** all of this works: groups rest between evenings, and the GM prepares. Only the chat needs one: then a hit die is rolled by the server as always, and shown
on the sheet alone. Death saves happen in play, so they need a live session like the other rolls; the boxes can always be ticked by hand.

**Who:** the character's player and the GM, as with editing and rolling; checked on the server. Other players see public fields (conditions) change, and have no buttons. Everybody's
open sheet follows the changes.

**5th Edition (version 3 of the template)**

| | |
|---|---|
| Hit points | Damage and Heal; temporary hit points go first. Coming back from 0 empties the death saves |
| Death saves | Roll at 0 hit points, until three of a kind. 10 or more is a success; a 1 counts as two failures; a 20 gives back 1 hit point. The chat names the result |
| Hit dice | Spending one rolls it + Constitution, and heals at least 1. Only when hurt |
| Also in play | Spell and pact slots, exhaustion, inspiration, concentration, conditions with their rounds, uses of features, number of an item |
| Short rest | Pact slots, features that recover on a "Short rest"; offers hit dice |
| Long rest | Hit points, all slots, hit dice, one level of exhaustion, features with "Short rest", "Long rest" or "Dawn"; temporary hit points and death saves go |

The two editions of the rules differ in how many hit dice a long rest returns: all of them, or half with the new field "Long rest returns only half the hit dice" ticked.
Failures from damage at 0 hit points are ticked by hand, and concentration isn't ended by itself: the sheet can't know.

**API** (all with `templateId` and `templateVersion`, as the others)
- `POST .../sheet/play` `{field, action, amount?, value?, shown?, column?, row?}` → the sheet. `action`: `CHANGE` (`amount`), `SET` (`value`, `shown`), `ADD_ROW`, `REMOVE_ROW` (`row`).
- `GET .../sheet/rests/{key}` → `{key, label, changes: [{field, column, row, label, from, to}]}`; `POST` the same with `{shown, skip}` (`skip`: places in the list) → the sheet.
- `POST .../sheet/rolls` takes `die`, and answers `{message, label, roll, critical, sheet}`: `message` is null without a live session, `sheet` null when nothing on it changed.
- `PATCH .../sheet` takes `shown`.

**Data (V25):** version 3 of the 5th Edition template. No value of a character changes.

**Left for later:** the hp of tokens and damage from the map (5.5), a rest for the whole party (with 5.5), money in play, a log of changes (5.9).

**Tests:** template checks, the arithmetic, rests, two people at once, outcomes and permissions on the server; what the page offers in Vitest.

**Size:** M, one branch: `feature/play-tracking`.

### 5.5 Token link and party view: details

Built on `feature/token-party-view`. A character's hit points and conditions exist once, on its sheet. Its tokens show them and the party view changes them, through the template's
roles, so nothing here knows 5th Edition.

**One copy.** A token of a character whose template has the role `hp` has no hit points of its own: it shows the sheet's. The same goes for the new role
`conditions`, separately. Damage on the map is the same request as on the sheet (`POST .../sheet/play`), so hits at the same moment both count and
temporary hit points go first. Every change of the sheet, however it is made, sends its tokens again to those who may see them. One character on three maps is the same
everywhere. NPCs and enemies keep working as they did.

```json
"roles": { "hp": "hp", "defense": "ac", "conditions": { "list": "conditions", "name": "name", "rounds": "rounds" }, ... }
```

- **`conditions`** names a `LIST` that can be changed in play, its `TEXT` column with the name and, optionally, a `NUMBER` column (`play`) with the rounds left.
  When the character's turn ends, one round goes from each condition that has rounds, and those without any left are removed from the sheet.
- **No such role** (Basic has neither): the token keeps its own hit points and conditions, and is edited as before.
- **Hit points that aren't filled in** on the sheet aren't shown on the token, and it isn't "down".

**Values already on tokens.** V26 copies them to the sheet where it would otherwise lose something: hit points if the sheet has none, and conditions it doesn't name yet. With tokens on several
maps, the one changed last counts. The token's own columns stay as they are: unused while the sheet has the role, and shown again if the character goes back to a
template without it. The server refuses to write to them meanwhile (400).

**Who sees what**

| | GM | The character's player | Other players |
|---|---|---|---|
| Hit points in numbers, defense, temporary hit points | ✅ | ✅ | ❌ |
| "Bloodied" (half or less) and "down" (0) | ✅ | ✅ | ✅ on a token they can see |
| Conditions | ✅ | ✅ | ✅ on a token they can see, if the template makes the list public |
| Change them | any character | their own | ❌ |

Bloodied and down say something about hit points that the sheet keeps private. That is on purpose, and the only exception: at a table everyone sees who is hurt, and it has been the rule for every
token since 4.7. It holds only for tokens on the map being shown, and never for hidden ones.

**Party view.** The group "Party" in the left panel of the live page. For the GM every character shows its `defense`, `hp`, `summary` and conditions, with or without a token
and with or without a map or a live session. Opening one gives damage and healing with the template's words, conditions to add and remove, and a link to the sheet. A player has the same for their own
character. It loads again at every change of a character.

**What earlier features left to 5.5**

| | |
|---|---|
| Damage taken off a token (5.3, 5.4) | **In:** the selected token of a character has the same buttons as its sheet |
| A rest for the whole party (5.4) | **In,** for the GM: a button per rest in the party view lists what each character gets back; characters can be left out. Every sheet rests by its own template, and one that changed meanwhile isn't touched but shown again |
| The sheet beside the map (5.3) | ✅ **Done in 5.11.** The button at the top of the live page, or Open sheet in the party panel, opens it right of the map; without room for both it lies over the map, on phones over all of it. It has nothing to do with which map is shown, asks before unsaved edits are lost, and stays open when the session ends. Import PDF and Change sheet are on the sheet's own page |
| Damage to several tokens at once | **Later,** with saves for half damage |

**API**
- `GET /campaigns/{id}/characters/party` → for each character the caller may change: `{characterId, characterName, campaignId, template, summary, defense, hp, conditions, rests}`. Changes go through `.../sheet/play` and `.../sheet/rests`.
- `PATCH .../tokens/{id}` answers 400 for hit points or conditions that a sheet keeps.

**Data (V26):** version 4 of the 5th Edition template, with the role `conditions`, and the copy described above.

**Tests:** the role's checks, what a token shows from each template, who sees what in answers and events, rounds at the end of a turn, the migration; what the page sends in Vitest.

**Size:** M, one branch: `feature/token-party-view`.

### 5.6 Review of other systems: details

Done on `feature/systems-review`: documents only. The [overview](systems/README.md) has the gaps put together with their sizes, where the app still assumes
5th Edition, the order of presets and the rights.

| System | What it tests in the engine | Result |
|---|---|---|
| [Powered by the Apocalypse](systems/powered-by-the-apocalypse.md) | 2d6 + stat with 6- / 7–9 / 10+ result bands, moves as text with rolls | Works with `outcomes`; lists need them too |
| [Pathfinder 2e](systems/pathfinder-2e.md) | Ranks that add the level, conditions with values (frightened 2) | Ranks work; values and doubled damage are missing |
| [Call of Cthulhu](systems/call-of-cthulhu.md) | Percentile, roll-under with hard (½) and extreme (⅕) successes, sanity and luck | Works with `outcomes`; bonus and penalty dice are missing |
| [Fate](systems/fate.md) | Fate dice, aspects, the ladder, stress and consequences | Mostly works; `4dF` and health that counts up are missing |
| [Blades in the Dark](systems/blades-in-the-dark.md) | Action ratings as dice pools, stress, harm, a crew sheet | Needs dice pools first |
| [Savage Worlds](systems/savage-worlds.md) | Die-type traits, exploding dice, the wild die, wounds | Needs the dice, wounds as health, and cards for initiative |
| [Daggerheart](systems/daggerheart.md) | Duality dice (hope and fear), thresholds | Mostly works; its licence allows only listed virtual tabletops |
| [Vampire / World of Darkness](systems/vampire.md) | d10 pools counting successes, hunger dice, two kinds of damage | Nearly all of its rolls are missing |

**What the dice and the engine need,** in the order of the presets (the codes are those of the overview):

1. 2d6 moves: shared outcomes (R1), outcomes in a list's column (R2), the licence shown with a preset (A10).
2. Ranked d20: damage doubled as a whole (R4), a value for a condition (A2), rules for ties in initiative (A4), names for the advantage buttons (R3).
3. Percentile: bonus and penalty dice (D2, R3), a character form without race, class and level (A7).
4. Fate: `4dF` (D1), boxes by formula (F1), health that counts up (A1).
5. Heist crew: the number and size of dice from a field (R5), counting dice in a result (R6).

Later, with the presets that need them: success counting (`5d10>=6`), exploding dice (`1d6!`), the best of different dice, questions when rolling, changes after a roll.

**A note on rights (not legal advice).** Game mechanics and terms such as "Strength" or "armor class"
are generally not protected, but rules text, setting names and trademarks are. So presets hold field
names and formulas only, with no rules text copied from books. The 5th Edition preset is named
generically ("5th Edition fantasy"), not with the trademarked game name. Where a system publishes an
open licence (for example the 5e SRD under CC BY 4.0, the rules of Pathfinder 2e under the ORC licence, and the SRDs of
Blades in the Dark, Fate and Dungeon World under CC BY 3.0), that licence and its attribution line are recorded with the
preset. An open licence for rules doesn't include the game's name. Call of Cthulhu's fan policy excludes virtual tabletops and
Daggerheart's licence allows only listed ones; see [rights per system](systems/README.md#rights-in-one-table). Get proper legal advice before MythKeeper is offered as a public service.


### 5.12 Import from a PDF: details

**What it reads.** The fillable sheet in the official layout, the way D&D Beyond exports it (Character → Export to
PDF). Its boxes are named (`CharacterName`, `CLASS  LEVEL`, `STR`, `spellName12`…), so values are read, not guessed
from the page. D&D Beyond's file has no form index, so the boxes are read from each page; it writes text in
Windows-1252 or as hex UTF-16 broken over lines, and both are decoded. The PDF is read in the browser with pdf-lib
(loaded only when used) and never uploaded. A scan or a flattened sheet has no boxes: the player is told so.

**Where.** "Import PDF" on a sheet the player can edit, and "Fill from a character sheet PDF" in Add Character, which
fills the form (name, race, class, level, size, the 5th Edition sheet) and then the new character's sheet.

**What goes where.** The preview lists parts, each ticked by default: class, level, subclass (from the "… Subclass"
feature) and background; ability scores; save and skill proficiency (P, E, H marks), with a bonus every save shares;
AC, initiative, speed, max HP, hit dice and inspiration; senses, resistances, languages and training; attacks; casting
ability, slots and any DC or attack bonus beyond the usual; spells by level (ritual from "[R]", concentration from the
duration); features split at their "*" entries with uses per rest; items, attuned items and coins; looks, personality
and backstory. AC and initiative are worked back from the PDF's totals (armor = AC − Dex modifier, uncapped), so the
sheet shows the same numbers. Lists are replaced; current HP, slots and hit dice already on the sheet stay.

**Not in the PDF.** Current HP, death saves and XP for milestone characters. The 2024 official sheet and other
layouts need a sample each before they can be mapped.

## Phase 6: Compendium & encounters ⏸ on hold

On hold by decision (2026-12-14): published rules content raises rights questions, and the sheet
engine comes first. When it resumes, it should be system-agnostic like the sheets: entries
(monsters, items, spells) use a template from Phase 5.

| # | Feature | Notes |
|---|---|---|
| 6.1 | ⏸ **Open-licence content** | Only content under an open licence (for example the 5e SRD, CC-BY-4.0), with its attribution |
| 6.2 | ⏸ **Stat blocks** | Monster and NPC stat blocks built on sheet templates, rolling into chat |
| 6.3 | ⏸ **Encounter builder** | Pick creatures, save the encounter, drop it onto a map (4.7) and into initiative (4.3). A difficulty estimate only where the system defines one |
| 6.4 | **Homebrew** (can come earlier) | User-made creatures and items per campaign. Doesn't depend on any licence, so it may be built before 6.1–6.3 to feed enemy tokens |
| 6.5 | ⏸ **Rules lookup** | Search entries from the live view; link them in chat and notes |

## Phase 7: Running the campaign

| # | Feature | Notes |
|---|---|---|
| 7.1 | ✅ **Scheduling** | Next session date and time (time zones), availability polls, RSVP, calendar export (`.ics`), shown on the dashboard. See the details below |
| 7.2 | ✅ **Notifications** | In-app notification list and optional email: session reminders, schedule changes, new handouts, mentions in chat, "your turn", new members. See the details below |
| 7.3 | ✅ **Party loot & inventory** | Shared treasure and items, who carries what, split coins. See the details below |
| 7.4 | ✅ **XP & milestones** | Award XP or milestone levels to the party or one player, with history. See the details below |
| 7.5 | ✅ **Player journals** | Each player's own notes between sessions: private, or shared with the table. See the details below |
| 7.6 | ✅ **Campaign lifecycle** | Archive or complete a campaign (read-only), transfer ownership, duplicate a campaign as a template. See the details below |
| 7.7 | ✅ **"Since last session"** | A feed of what changed (new quests, NPCs met, loot) to read before playing. See the details below |
| 7.8 | ✅ **Export & backup** | Export a campaign as JSON (and import it back), and print or PDF parts of it (session log, NPCs, sheets). See the details below |
| 7.9 | ✅ **Session zero** | House rules, tone, safety settings (4.13) and expectations in one page the players accept. See the details below |
| 7.10 | 💡 Campaign templates | Start from a template (one-shot, sandbox, published-style adventure skeleton) |

### 7.1 Scheduling: details

Built on `feature/scheduling`. The Schedule panel at the top of the campaign page, and Next Sessions on the dashboard.

- **Planned sessions:** GMs plan a title, a start, a length (15 minutes to 24 hours), and if they like a place (an address, or a link, which can then be clicked) and notes. Up to 20 at a time, at most two
  years ahead. Every member sees them all. One stays until it is over; after that the API no longer finds it. What was played belongs in the session log, which this doesn't touch.
- **Time zones:** the server stores and sends instants (UTC). Each browser shows them, and takes what a GM types, in its own time zone, and the page names that zone. Nothing about a
  person's zone was stored; 7.2 added it to the account, for emails only.
- **Who is coming:** Coming, Maybe or Can't come; choosing the same one again takes it back. Everyone answers for themself, GMs too, and everyone sees all answers and who hasn't given one.
- **Moving the start clears the answers**, since nobody has said yes to the new date; the form warns first. Another length, title or place keeps them. An answer says which date it is for, so one
  from a page that still shows the old date is refused (409) instead of counting for the new one.
- **Polls:** a GM offers 2 to 20 dates (up to 5 polls at a time), and everyone says for each date: suits me, if needed, or doesn't suit me. Changing a poll keeps the votes of the dates that stay. A date that has
  passed is closed. **Pick** plans the session on that date, takes its votes over as the answers, and deletes the poll.
- **Calendar file:** the calendar button gives one session as `.ics`, in UTC, so that each calendar shows its owner's time. It is a copy: after a change, adding the new file updates the event in calendars that
  follow the standard (same UID, higher SEQUENCE).
- **Dashboard:** the next 5 sessions over all campaigns with my own answer, and a notice for each poll with a date I haven't answered.
- **Up to date:** every change sends SCHEDULE_CHANGED to the table. It carries nothing; the page loads the schedule again.
- **Leaving:** a member's answers and votes belong to the membership in the database, so they go with it, and someone who comes back is asked again. Deleting the campaign deletes its schedule.
- **Used by 7.2:** "planned", "moved" and "cancelled" each have one place in `ScheduledSessionService`, and picking a date is in `SchedulePollService`.
- **Not part of it:** repeating sessions, a calendar address to subscribe to (it would need a secret link), and a comment with an answer.
- **Data (V31):** `scheduled_session`, `scheduled_session_answer`, `schedule_poll`, `schedule_poll_option` and `schedule_poll_vote`.
- **Tests:** over HTTP, who may do what, strangers and other campaigns, dates, limits, answers when the date moves, polls, leaving and deleting, the calendar file and the dashboard; on the page, times in several zones and
  over a clock change.

### 7.2 Notifications: details

Built on `feature/notifications`, with the email service (X.12). The bell at the top of every page, and Notifications in Settings.

- **What there is:** a session reminder; a session planned, moved or cancelled, and a new poll; a handout shown to me; an @mention or whisper in the live chat; my turn in combat; and, for GMs, someone
  who joined with an invite code. Nobody is told what they did themself.
- **Invites:** a code isn't addressed to anyone, so there is nobody to notify of one. What makes sense today is the other end, "Pip joined". An invite sent to a person by email is what is left of 8.8.
- **Secrets:** a notification is stored as a pointer (this handout, this chat line), without text. What it says is read from there each time, by the same rules as the thing itself (`NotificationReader`).
  A handout that is taken back, a GM-only chat line after a DM became a player, a session log entry that was made GM-only, a hidden token's turn: no longer shown, not counted, not emailed.
  The rows go with the thing, the membership and the campaign (foreign keys).
- **Safety tools make none**, on purpose: its time and order could point at who it was.
- **Mentions:** `@` and a username, display name, character name or first word of one, also in quotes; `@gm` is all GMs. Only people who may read the line are told, and the writer doesn't learn who wasn't.
- **Your turn** lasts as long as the turn: it goes when the turn moves on, the token is hidden or the map is put away.
- **Reminders** come a day before the start, or an hour before if the session is planned later than that; not to those who said they can't come. When one is due is stored with the session (`remind_at`) and cleared
  in the same transaction that makes the reminders, so a restart neither loses nor repeats one. Moving a session sets it again and removes what was said about the old date. One that is missed
  until after the start is dropped.
- **Made after the commit**, one at a time (`NotificationQueue`), so a notification can't hold up or undo what someone did. If the server dies within that moment, that one is lost (never a reminder).
- **The bell** has its own connection to `/user/queue/notifications`, which only says "changed"; the list is then loaded again. On the live page, what that page shows anyway counts as read.
  At most the newest 100 are kept, for 60 days.
- **Choices:** per person and kind: off, in the app (the default), or also by email. They hold for all campaigns.
- **Email:**
  - Off until the server has a mail server and a sender (README). Any provider works, over SMTP. Nothing was tried with a real one yet.
  - Opt-in twice: the address has to be confirmed with a code (anyone can register with any address), and then each kind is ticked.
  - Only about what is still unread after 5 minutes, and at most one every 10 minutes, with everything that is due in it. Rights and choices are looked up again just before. It is marked as sent
    first, so a crash can lose an email but not send it twice. If the mail server refuses, it is tried 3 times.
  - An email can't be taken back, so it never holds a handout's title or a word of the chat, only that there is something to read.
  - Times are in the time zone of the account, which is new in Settings. Confirming the address fills in the browser's if there is none. Without one, emails say UTC.
- **For later:** 8.1 and 8.2 can use `Mailer`, and 8.2 `EmailConfirmationService`; **whatever lets a user change their address must clear or renew `email_confirmed_at`**. A new kind of notification needs a
  `NotificationKind`, a case in `NotificationReader` that proves the reader may see it, and an event.
- **Not part of it:** browser push, muting one campaign, choosing when the reminder comes, unsubscribing without signing in, names offered while typing `@`, and limits on how often someone can mention others (X.15).
- **Data (V32):** `notification`, `notification_preference`, `email_code`, `time_zone` and `email_confirmed_at` on `app_user`, `remind_at` on `scheduled_session`.
- **Tests:** over HTTP with a clock that can be set and a fake mail server: who hears of what and who doesn't, every way above in which access ends, reminders when a session moves, and the email rules; on the page, the texts,
  links and what the live page counts as read.

### 7.3 Party loot: details

Built on `feature/party-loot`. The Party Loot panel on the campaign page, and the gem button at the live table.

- **Three places:** the party's stash, what each character carries of the loot, and treasures the GMs prepare. Items have a number, notes everyone reads and notes for GMs only ("cursed").
- **Any game system:** a campaign starts without money. GMs name the kinds it has (gold, credits; up to 10). There are no rates between them, so nothing is ever converted.
- **Character sheets are separate.** A sheet's items and coins are the character's own business, seen only by their player and the GMs, and differ per template. The loot is what the table shares and everyone sees.
  Nothing is copied or written from one to the other, and the page says so. Someone who wants a thing on their sheet writes it there and marks it as used up here.
- **Who may do what:** every member sees the stash and what each character carries. Players add to, take from and change the stash and their own characters, and may give to any character someone plays.
  Nobody but a GM takes from another's character, or gives to one that nobody plays (no player could get it back). GMs do everything.
- **Treasures** don't exist for players: not found, not in the list, the log or the search, and a change in one sends an event to the GMs only. The limit on items counts them apart, as a shared one would tell how many there are.
  Giving one out moves everything to the stash and tells the table what was found, never the treasure's name. Single things can be moved out of it, and back.
- **At the same time:** every change locks the campaign's loot (`party_loot`) and then reads. Changes are differences and name who had the thing, so the second of two who take the same sword, or spend the same
  coins, is refused (404 or 409) and sees how it is now.
- **Splitting:** each currency on its own, the same whole number for everyone chosen, and what doesn't divide stays in the stash. The form shows it before it happens.
- **Characters and members:** released, reassigned or left by their player, a character keeps what they carry. Deleting a character puts it back in the stash, also when that goes over a limit. Deleting the campaign deletes its loot.
- **The log** holds the last 100 changes as text, as anyone may change the stash. A split and a found treasure are also said in the live chat.
- **Up to date:** LOOT_CHANGED carries nothing; the page loads the loot again, also when the characters change.
- **Not part of it:** values and weights, exchange rates, pictures, undo, a notification for found loot, and loot in the search. Unique items with a history are 3.6; 7.7 can use the log.
- **Data (V33):** `party_loot`, `loot_currency`, `loot_treasure`, `loot_item`, `loot_money`, `loot_log`.
- **Tests:** over HTTP, who may do what, every way to a treasure, splits that add up, deleting and leaving, limits; with two connections at once, taking, spending, splitting and giving to a character that is being deleted;
  on the page, the share, the places offered and the money texts.

### 7.4 XP and milestones: details

Built on `feature/xp-milestones`. The Advancement panel on the campaign page, under Party Loot.

- **XP or milestones:** a GM chooses per campaign; milestones is the default. With milestones only levels are awarded and XP isn't shown; with XP both are.
- **Awards:** a GM picks characters (it starts with those someone plays, or all while nobody plays any), XP or levels, how much and, if they like, why. XP goes to each, or is split evenly and what doesn't divide is dropped; the form shows it first.
  At most 10 levels at once and level 30 at most; if one character would go over, nobody gets it.
- **XP doesn't level up by itself:** systems differ. For 5th Edition sheets the panel says how much the next level needs, or that it is reached; the GM then awards the level.
- **History:** every member sees each award, who gave it, when, and who got how much (the newest 200). A deleted character's name stays in it. Award texts are also said in the live chat.
- **Taking back:** a GM can take an award back from the characters still there, and it leaves the history. If a character no longer has that much (the GM lowered the level by hand), it is refused.
- **At the same time:** an award locks the GM's membership, then its characters in id order; taking back locks the award first. Character edits lock only the character.
- **Up to date:** CHARACTERS_CHANGED; the panel and the characters load again. The character's own response now has `xp`.
- **Not part of it:** a notification for an award, per-player journals of it, awards at the live table, and XP tables for other systems (with their presets, 5.7).
- **Data (V34):** `campaign.advancement`, `player_character.xp`, `advancement_award`, `advancement_share`.
- **Tests:** over HTTP, who may do what, milestones, each and split XP, taking back with a deleted character and a refused one, limits; on the page, the split, preview and history texts.

### 7.5 Player journals: details

Built on `feature/player-journals`. The Journals panel on the campaign page, under Advancement.

- **Everyone writes:** players and GMs alike. An entry has a title, text and, if wanted, the session it is about (only sessions the writer can see).
- **Private means private:** nobody but the author learns of a private entry, GMs included. For anyone else it reads as not found, and changing it sends no event.
- **Shared** entries are read by the whole table. Sharing and making private again are one tick box; only the author changes or deletes an entry.
- **Reading:** newest first, filtered by All, Mine or The table's; long entries fold. A hidden session's name isn't shown to players, even on a GM's shared entry.
- **Up to date:** JOURNAL_CHANGED, only when a shared entry was written, changed, deleted or made private.
- **Members and sessions:** someone who leaves keeps their entries; shared ones stay readable under their name. Deleting a session only removes the link; deleting the account deletes the entries.
- **Not part of it:** formatting (summaries are plain text too), comments, search, notifications, and entries at the live table. 7.7 "Since last session" can list shared entries.
- **Data (V35):** `journal_entry`.
- **Tests:** over HTTP, who reads and changes what (GMs included), sessions the writer may and may not link, validation, which changes tell the table; on the page, the filters, folding and ordering.

### 7.6 Campaign lifecycle: details

Built on `feature/campaign-lifecycle`. The buttons under the campaign's name; the campaign list shows completed and archived campaigns apart.

- **Completed or archived:** the owner marks a campaign completed (the story is over) or archived (put away), and can open it again. Not during a live session.
- **Read-only, in one place:** `ReadOnlyCampaignGuard` refuses every change under `/api/v1/campaigns/{id}` with 409 while it isn't active, so no feature can forget it.
  Still allowed: opening it again, handing it over, duplicating, deleting, and leaving. Non-members get the usual 404. Nobody joins by invite. A change that started before archiving finishes.
- **On the page:** a banner says since when and that nothing can be changed. Edit and starting a live session are hidden; other buttons answer with the 409.
- **Nothing is planned:** no reminders for its planned sessions, and its sessions and polls leave the dashboard. Nothing is deleted, so opening it again brings them back.
- **Handing over:** the owner picks another member, who becomes the owner; the old owner stays on as a DM. Immediate, after a confirmation.
- **Duplicating:** OWNER/DM start a new campaign of their own with the settings (characters, advancement, initiative), locations, NPCs (without pictures, as those files belong to the old campaign),
  quests (all active again), lines and veils, and kinds of money. Not members, characters, sessions, maps, handouts, loot, the schedule or journals. Works on put-away campaigns too.
- **Not part of it:** an event that updates open pages when the status changes, a notification to the new owner, accepting a handover, and copying maps and pictures.
- **Data (V36):** `campaign.status`, `campaign.status_changed_at`.
- **Tests:** over HTTP, what is refused and still allowed when read-only, who may change the status, live sessions, joining, handing over (also while archived), what a duplicate holds; on the page, the grouping.

### 7.7 "Since last session": details

Built on `feature/since-last-session`. The What's new panel under the search on the campaign page.

- **Since when:** the end of the campaign's last live session, named and linked when the reader may see its log entry; without one, the last 14 days. The panel also offers the last 7 or 30 days.
- **What:** session log entries, quests, NPCs and places made or changed (marked new or changed); handouts a GM showed the reader; the loot log; XP and level awards; journal entries others shared.
  Grouped by kind, newest first, the first 8 and then all (at most 100). Sessions, quests, NPCs and places open like search results.
- **As the reader may see it:** GM_ONLY items only for GMs; GMs don't get handouts (they made them) and nobody gets their own journal entries.
- **Nothing is stored:** one SQL query over what the features keep, like the search. Older tables keep local times; the query reads them in the server's zone.
- **Not part of it:** what each member has already read (a per-person "since my last visit"), characters and maps, deleted things, and a notification or email digest.
- **Tests:** over HTTP, what players and GMs see since an ended session, hidden sessions, handouts, loot, awards and journals, the 14-day default, a chosen time and its limits; on the page, the ranges, grouping and wording.

### 7.8 Export & backup: details

Built on `feature/export-backup`.

- **Export (OWNER/DM):** Export on the campaign page saves `<name>.mythkeeper.json`: the settings, places (with their tree), NPCs, quests, the session log, characters with their sheet values and template, lines and veils, and currencies. GM notes and GM-only things are in it, so players can't export.
  Things inside the file point at each other by `key`. The file has a format name and a version (1); fields an import doesn't know are ignored.
- **Import (anyone):** Import on the campaigns page makes a new campaign the importer owns. Characters are nobody's until claimed; a sheet template this server doesn't have becomes the basic sheet, and values a field refuses are left out.
  The whole file is checked first (format, version, keys that lead nowhere, a place inside itself, repeated session numbers or currencies), so a bad file makes nothing.
- **Print (anyone):** Print opens a page without the app around it: the session log in play order, quests, NPCs and places (with what they are inside), chosen by section. GMs can add their notes and hidden entries. The browser's print dialog prints it or saves a PDF.
- **Not part of it:** members, uploads (maps, pictures, handouts), loot holdings and log, the schedule, journals, awards and the live chat log; restoring over an existing campaign; printing character sheets (5.10).
- **Tests:** over HTTP, a file to a campaign and back to the same file, who may export, and bad files that make nothing; on the page, file names, reading a file, play order and place names.

### 7.9 Session zero: details

Built on `feature/session-zero`. The Session zero panel above the lines and veils on the campaign page.

- **Written by GMs:** tone and themes, house rules, and expectations, each free text. The lines and veils (4.13) are shown as part of it, right below.
- **Accepted by each member:** a player reads it and taps "I've read it and accept"; the panel then folds and says when. GMs see who accepted, who accepted an older version and who hasn't yet.
- **Changes:** a change raises the version and asks everyone again; a GM can untick that for a typo. Two GMs can't overwrite each other: a save from an older copy is refused.
- **Carried along:** a duplicated or imported campaign gets the text (export files have it as `sessionZero`), never anyone's answers. A completed or archived campaign can't be changed or accepted.
- **Not part of it:** blocking play until everyone accepted, reminders or emails, comments or questions on it, and ready-made texts.
- **Tests:** over HTTP, nothing written, writing and accepting, asking again, typo changes, older copies, duplicates and exports; on the page, answer states and counts.

## Phase 8: Accounts & community

| # | Feature | Notes |
|---|---|---|
| 8.1 | ✅ **Password reset by email** | Needs an email service (X.12). Signed, short-lived reset links. See the details below |
| 8.2 | ✅ **Email verification & change email** | Settings → Email address: confirm it, or change it with your password and a code sent to the new address; the old one stays until then, and is told afterwards if it was confirmed. The dashboard reminds until it is confirmed (it blocks nothing). Needs a mail server (X.12): without one the address can't be changed |
| 8.3 | ✅ **Sign out everywhere & sessions** | Settings lists the signed-in devices ("Firefox on Windows", last used, signed in on), each with a sign-out button, plus "Sign out other devices" and "Sign out everywhere". Any sign-out, and a password change, now takes effect at once: access tokens carry their sign-in's id, and live connections are closed. Only the browser and system names are kept, never an address |
| 8.4 | **Sign in with Google / Discord** | OAuth on top of username and password |
| 8.5 | 💡 Two-factor sign-in | Authenticator app codes |
| 8.6 | **Profile** | Avatar (3.2), pronouns. The time zone is done (7.2) |
| 8.7 | ✅ **Delete my account & download my data** | Settings → Your data and account. **Download:** a ZIP with `my-data.json` (profile, devices, characters, journals, answers, own chat messages) and each owned campaign as an importable file; no uploads yet. **Delete:** asks for the password. Owned campaigns others play in must be handed over or deleted first; those nobody else is in go too, after being listed. The `app_user` row is really deleted: private things cascade, authorship becomes null ("Deleted user"), characters stay unclaimed. Names in log lines are replaced in the campaigns they were still in, unless someone there has the same name. **A new table that points at `app_user` must choose CASCADE or SET NULL, and new personal data belongs in `AccountExportService`** |
| 8.8 | ✅ **Invite by link** | On `feature/join-links`. An invite code as a link (`/join#CODE`) and a QR code. The page says who invites to what, signed in or not, and nothing else about the campaign; signing in or up leads back to it (a new account is signed in at once). The code is after the `#` and sent in a request body, so no log has it. The table screen can show a QR code too (4.21): its invite is for a player and lasts at most a day. **Left:** sending invites by email, which needs a mail server (X.12) |
| 8.9 | ✅ **Onboarding** | On `feature/first-steps`. A checklist on the dashboard of new accounts, a GM's or a player's. It ticks itself off from what exists (`FirstStepsService`), can be skipped, and goes away once finished; Settings brings it back. Empty pages of a campaign say what belongs there, with one button. ✅ **Sample campaign**, on `feature/sample-campaign`: "The Drowned Bell", with 3 maps, 5 heroes, a story and a guided tour in its last session; from the dashboard or the Campaigns page. It doesn't tick off first steps |
| 8.10 | 💡 Looking for group | Public campaign listings players can apply to |

### 8.1 Password reset: details

Built on `feature/password-reset`. "Forgot your password?" on the login page.

- **Asking:** the person types their email address. The answer is always "if it belongs to an account, a link is on its way", and the email is sent afterwards on the notification queue, so neither the answer nor its timing tells whether an address has an account. Addresses match in any case.
- **The link:** `/reset-password#token=…`, random, 32 bytes. Only its SHA-256 hash is stored. It works once, for 30 minutes, and a newer link replaces it. In the fragment, the token never reaches a server log; the page takes it out of the address bar.
- **Limits:** at most one link a minute and five a day per account, silently, so nobody's inbox can be filled from here. Disabled accounts get none.
- **Setting the password:** at least 8 characters, typed twice. Every device is signed out, this one too, and the address counts as confirmed (the link reached it).
- **Without email:** a server with no mail set up says so on the page; passwords can then only be changed while signed in.
- **Not part of it:** resetting by username, security questions, and a general rate limit per IP address (X.15).
- **Tests:** over HTTP, a link that works once and signs out everywhere, unknown addresses, replaced and expired links, the daily limit, and no email; on the page, reading the link and checking the new password.

## Phase X: Platform (ongoing)

| # | Item | Priority |
|---|---|---|
| X.1 | ~~Untrack `application-prod.properties`, read config from env vars~~ ✅ done (the file was empty; no secret to rotate) | — |
| X.2 | ~~Delete the leftover character WIP files so `npm run build` passes~~ ✅ done | — |
| X.3 | ✅ GitHub Actions: `mvn test` (Postgres service container) + `npm ci && npm run lint && npm run build` | High |
| X.4 | Testcontainers for integration tests (removes the dependency on a hand-run local DB) | High |
| X.5 | 🟡 Vitest is set up with tests for the tabletop's pure logic. Still to do: Testing Library and tests on AuthContext and the forms | High: the tabletop is the first large frontend feature |
| X.6 | Dockerfiles for backend and frontend; compose runs the full stack | Medium |
| X.7 | 🟡 Refresh tokens in an httpOnly cookie, rotated, with reuse detection; silent renewal in the app and the live connection. Sign-in throttling is done (on `feature/login-throttling`): 5 wrong passwords per username or 30 per address in 15 minutes. Still to do: case-insensitive usernames | High |
| X.8 | Data fetching: adopt TanStack Query once there are more screens (caching, invalidation) | Low |
| X.9 | Shared UI kit: use `ui/Button`, `ui/Input` and `ui/Card` consistently (many inline-styled inputs today) | Medium |
| X.10 | End-to-end browser tests (Playwright) for sign-in, campaign, live session and tabletop flows | Medium |
| X.11 | Object storage (S3-compatible) for images, image thumbnails and compression, per-campaign storage quotas | Medium (after M2 of 4.7) |
| X.12 | 🟡 Email service (transactional email for 8.1, 8.2, 7.2): plain text over SMTP, off until configured (7.2). Still to do: choose a provider and try it, HTML emails, bounces | Medium |
| X.13 | ✅ Observability: error codes, errors of server and browser kept for 30 days, a crash page, a status page for whoever runs the server, JSON logs in production (details below) | Medium |
| X.14 | Deployment (behind a proxy, set `server.forward-headers-strategy` so sign-in throttling and the limits by address (X.15) see the real address, and only then): HTTPS, domain, production profile, database backups and a tested restore. Serve the built frontend (`npm run build`), never `npm run dev`: the dev server's phone link opens it to the network without HTTPS | High before real users |
| X.15 | ✅ Rate limiting: chat and rolls, mentions and whispers, uploads, exports and imports, invite codes, password checks, sign-ups and reset links (details below) | Medium |
| X.16 | WebSocket scaling: a broker relay (for example RabbitMQ) so more than one backend server can run | Low until needed |
| X.17 | Accessibility pass (keyboard, contrast, screen readers) and a phone/tablet pass across all pages (the menu and header are done, on `feature/phone-and-restart-fixes`) | Medium |
| X.18 | ✅ Legal pages: terms, privacy policy, cookie notice, credits (SRD attribution goes there with 6.1). On `feature/legal-pages`: one public page, `/legal`, linked from sign-in, sign-up and the sidebar; who runs the site, a contact and the governing law come from `APP_LEGAL_*`. Only a strictly necessary cookie, so no consent banner. Not legal advice: have the text checked before opening to the public | High before real users |
| X.19 | Admin tools: find and disable a user, handle abuse reports, see storage use | Low |
| X.21 | ✅ **Public IDs & anti-enumeration**: random 12-character IDs in every URL, API path, topic and image link instead of database numbers; readable campaign links (`/c/k3x9QvT2mbZp/curse-of-the-hollow-king`); 404 for "not yours" as well as "missing"; login timing, Swagger off in prod, security headers. See [PUBLIC_URLS_PLAN.md](PUBLIC_URLS_PLAN.md) | High before real users |
| X.20 | 💡 Translations (i18n) and an installable app (PWA) | Low |

---

## Open decisions

| Decision | Options | Recommendation | Blocks |
|---|---|---|---|
| ~~Game system for sheets~~ | Decided 2026-12-14: **system-agnostic** sheet engine with presets, starting with a 5th Edition fantasy preset; review other systems, then a custom builder with notes comparing it to the 5e preset. The compendium is on hold | — |
| Hosting model | Self-hosted for your group, or a public service | Decide before X.14: a public service needs 8.x, X.12–X.15 and X.18 first | X.14, Phase 8 |
| Paid features | Free, or free with paid storage or features | Leave out until there are users; keep quotas (X.11) configurable. The fan licences of Savage Worlds and the World of Darkness hold only while MythKeeper is free (5.6) | X.11 |

---

## Recommended next build order

1. ~~**X.1**: untrack the prod config~~ ✅ done.
2. ~~**1.1 + 1.2**: member and invite management~~ ✅ done. This makes the DM role real, and the visibility rules
   in later phases depend on it.
3. ~~**1.6 + X.3**: Swagger and CI~~ ✅ done.
4. ~~**2.4 → 2.1**: the visibility helper, then the session log~~ ✅ done. Summaries are plain text for now; a markdown renderer and a cross-campaign `/sessions` page (to enable the sidebar item) are follow-ups.
5. ~~**2.2, 2.3**: NPCs and quests~~ ✅ done. Phase 2 is complete apart from search (2.5).
6. ~~**1.3, 1.4, 1.5**: dashboard stats, page titles, My Characters~~ ✅ done.
7. ~~**1.7**: Settings~~ ✅ done. **Phase 1 is complete.**
8. ~~**2.5**: campaign search~~ ✅ done. **Phase 2 is complete.**
9. ~~**4.1 + 4.6**: dice roller and live session~~ ✅ done.
10. ✅ **4.7 live tabletop** (with 3.2 uploads and 3.3 maps), on `feature/live-tabletop`, with the first X.5 frontend tests.
11. ✅ **X.7 refresh tokens**, on `feature/refresh-tokens`: players stay signed in through a session.
12. ✅ **5.0 claimable characters**, on `feature/claimable-characters`: the GM prepares the party and players claim
    their character.
13. ✅ **X.21 public IDs**, on `feature/public-ids`: no database number leaves the server, and links are readable. See [PUBLIC_URLS_PLAN.md](PUBLIC_URLS_PLAN.md).
14. ✅ **4.3 initiative**, on `feature/initiative`, and **4.8 grid and measuring**, on `feature/grid-measuring`: combat is playable.
15. ✅ **4.19 creature sizes**, on `feature/token-sizes`: 5th Edition token sizes, Tiny to Gargantuan.
16. ✅ **5.1 sheet engine**, on `feature/sheet-engine`.
17. ✅ **5.2 5th Edition preset** (with choosing a character's template), on `feature/5e-preset`, and
    **5.3 click to roll**, on `feature/click-to-roll`, and **5.4 play tracking**, on `feature/play-tracking`, and
    **5.5 token link and party view**, on `feature/token-party-view`.
18. ✅ **5.6 review of other systems**, on `feature/systems-review`: [docs/systems](systems/README.md).
    **Phase 5 is paused here:** 5.7 to 5.10 wait until they are asked for (5.11 is done). Then: 5.7, one branch per preset with the engine parts it
    needs (2d6 moves, ranked d20, percentile, Fate, heist crew), and 5.8 the custom sheet builder; Daggerheart, Savage Worlds style and
    d10 pools after it, if wanted and allowed.
19. 6.4 homebrew creatures, if enemy tokens need stat blocks before the compendium resumes. The rest of Phase 6 stays on hold.
20. ✅ **4.14 chat log and recap**, on `feature/session-chat-log`, and **4.9 fog of war**, on `feature/fog-of-war`, and
    **4.11 token images**, on `feature/token-images`, and **4.12 handouts**, on `feature/handouts`, and
    **4.13 safety tools**, on `feature/safety-tools`.
21. ✅ **7.1 scheduling**, on `feature/scheduling`, and **7.2 notifications** (with X.12 email), on `feature/notifications`, and
    **7.3 party loot**, on `feature/party-loot`, and **7.4 XP and milestones**, on `feature/xp-milestones`, and **7.5 player journals**, on `feature/player-journals`, and **7.6 campaign lifecycle**, on `feature/campaign-lifecycle`, and **7.7 "Since last session"**, on `feature/since-last-session`, and **7.8 export & backup**, on `feature/export-backup`, and **7.9 session zero**, on `feature/session-zero`.
    Phase 7 is done but for 7.10 campaign templates, an idea.
    Since then: ✅ **4.10 drawing on the map**, on `feature/map-drawing`.
    Before that: ✅ **sample campaign**, on `feature/sample-campaign`.
    Before that: ✅ **8.9 first steps**, on `feature/first-steps`.
    Before that: ✅ **8.8 join links**, on `feature/join-links`.
    Before that: ✅ **4.21 table screen**, on `feature/table-screen`.
    Before that: ✅ **5.11 sheet beside the map**, on `feature/sheet-beside-map`.
    Before that: ✅ **look-and-feel pass** (one look for buttons, inputs and panels; phone layouts; no light flash in dark mode), on `feature/look-and-feel`.
    Before that: ✅ **campaign menu** (not in the map before: every part of a campaign is a page of its own, listed in the left menu, and the campaign opens on an overview), on `feature/campaign-menu`.
    Before that: ✅ **4.20 nameplates and enemy groups**, on `feature/token-groups`, and its round 2, on `feature/token-groups-round2`.
22. Before inviting people outside your group: **X.14 deployment, X.18 legal pages, 8.1–8.3, 8.7, X.13 observability, X.15 rate limiting, and X.21 checked end to end**.
    Done: ✅ **8.1 password reset**, on `feature/password-reset`, and ✅ **sign-in throttling** (from X.7), on `feature/login-throttling`, and ✅ **recently deleted** (not in the map before: deleted NPCs, quests, locations and sessions come back for 30 days), on `feature/recently-deleted`, and ✅ **X.18 legal pages**, on `feature/legal-pages`, and ✅ **8.3 signed-in devices**, on `feature/signed-in-devices`, and ✅ **8.2 change email**, on `feature/change-email`, and ✅ **8.7 delete account and download data**, on `feature/delete-account`. X.14 deployment waits for a choice of host and domain.
    Also ✅ **X.15 rate limiting**, on `feature/rate-limits`, and ✅ **X.13 observability**, on `feature/observability`, and ✅ **X.21 checked end to end**, on `feature/public-id-check`. Paused by choice, the app itself comes first: X.14, and after it hiding "Email already exists" at sign-up.

### X.13 Observability: details

Built on `feature/observability`. Everything stays on this server; no outside service.

- **Error codes:** an unexpected server error answers "Something went wrong on the server. Error code: K7P2-9QXA". The log has the whole error under that code, the status page its kind.
- **Crash page:** when a page breaks, the menu stays and the page says so, with a code, *Reload* and *Go to the dashboard*. Going to another page works again.
- **Browser errors** (rendering, event handlers, promises) go to `POST /client-errors`: at most 5 different ones per page load, limited by network address, without the sign-in. Failed requests aren't sent: the server knows those.
- **Background errors** (scheduled jobs, notifications, the live connection) are picked up from the log: every ERROR with an exception.
- **What is kept, for 30 days:** the kind of error, where in the code, the address or page without ids, and when. **Never** who, nor the text of a server exception, which can quote what someone wrote. In a browser's message, quoted text goes unless it looks like a name in the code. At most 500 kinds from browsers.
- **Never kept:** errors on the X-card and safety topics, not even with a code. A time alone could give a tap away (4.13).
- **Status page (`/admin`):** uptime, database, file storage (a test file), disk space, the mail server (signs in, sends nothing), and the errors in groups. Look one up by code; remove a group once it is dealt with.
- **Who sees it:** usernames in `app.admin.usernames`. Everyone else gets 404. Nobody can sign up under a listed name, in any case. An admin sees nothing else more than others.
- **Not kept:** errors while the database can't be reached (only in the log), and refusals such as 400 or 404.
- **Not part of it:** alerts by email, charts over time, request metrics, and source maps for the browser's built code.

### X.15 Rate limiting: details

Built on `feature/rate-limits`. A controller method says `@RateLimited(Limit.…)`; the numbers are in `common/ratelimit/Limit.java`.

| Limit (`app.rate-limits.…`) | Default | Counts |
|---|---|---|
| `chat` | 20 in 10 seconds | Chat lines, commands and sheet rolls together |
| `chat-steady` | 300 in 10 minutes | The same |
| `draw` | 300 a minute | Drawing, erasing and undoing on maps |
| `notify` | 20 a minute | Whispers, chat lines with an `@`, showing a handout again |
| `upload` | 150 an hour | Maps, pictures, handouts (editing a handout too) |
| `heavy` | 10 in 10 minutes | Campaign export, import and copy; the data download |
| `join` | 10 in 15 minutes | Invite codes tried, right or wrong |
| `password` | 10 in 15 minutes | Changing the password or email address, deleting the account |
| `register` | 20 an hour | Sign-ups, by network address |
| `password-reset` | 20 an hour | Reset links asked for, by network address |
| `client-error` | 30 in 10 minutes | Errors that browsers report (X.13), by network address |

- **Who is counted:** the signed-in person, across all their devices and campaigns; before signing in, the network address (an IPv6 /64 counts as one). One person's flood never blocks another.
- **Over a limit:** 429 with `Retry-After`, and a message saying when to try again. Nothing is saved or sent, and refused tries don't count. What was typed in the chat stays there.
- **Settings:** each number can be changed, and 0 turns that limit off. The time spans are fixed.
- **Never limited:** the X-card.
- **In memory:** counts start afresh when the server restarts, and each server would count for itself (X.16). Sign-in throttling is in the database.
- **Not part of it:** storage quotas (X.11), limits on tokens, fog and other edits, on session refresh (its tokens can't be guessed) and on 404s.

## Conventions for new features

- Backend package per feature under `campaign/<feature>/{controller,dto,entity,repository,service}`.
- A new entity users can see extends `PublicEntity` and its migration adds `public_id CHAR(12) NOT NULL UNIQUE`.
  Responses use `getPublicId()`; ids coming in are marked `@PublicId`. Build links with `campaignPaths.ts`.
- Every campaign-scoped endpoint starts with `campaignService.getAccess(id, user)` and passes the
  role into the service. Permission rules live in the service and get unit tests.
- New Flyway migration per change (`V7__...`). Never edit or renumber one that has been applied
  outside your machine.
- List queries fetch-join whatever the response mapper reads.
- Frontend feature folder `features/campaign/<feature>/{components,services,types}`. API calls go
  through `api` and errors go through `getErrorMessage()`.
