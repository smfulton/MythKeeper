# MythKeeper: Feature Map & Build Plan

_Companion to [CURRENT_STATE.md](CURRENT_STATE.md) and [LIVE_TABLETOP_PLAN.md](LIVE_TABLETOP_PLAN.md). Updated 2026-12-14._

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
            ├─► Phase 5 Characters (sheets, click-to-roll)  ─► Phase 6 Compendium & encounters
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
| 1.2 | ✅ **Invite management** | List active invites, revoke, choose role (PLAYER/DM) and expiry; expired → 410 | S |
| 1.3 | ✅ **Dashboard stats** | `GET /users/me/summary` (campaigns, my characters, visible sessions, visible active quests) | S |
| 1.4 | ✅ **Header titles & breadcrumbs** | Per-route title, campaign name, breadcrumb, browser tab title | S |
| 1.5 | ✅ **My Characters page** | `/characters` across all my campaigns (enables the sidebar item); `GET /users/me/characters` | S |
| 1.6 | ✅ **API docs** | springdoc-openapi (Swagger UI at `/swagger-ui.html`), permitted in security | S |
| 1.7 | ✅ **Settings / profile** | Change display name and password, theme (enables the Settings item). Still to add: change email, sign out other sessions (needs X.7) | M |

## Phase 2: Play content ✅

| # | Feature | Data model sketch | Notes |
|---|---|---|---|
| 2.1 | ✅ **Session log** | `game_session(id, campaign_id, number, title, played_on, summary_md, gm_notes_md, visibility)` | Markdown editor; GM-only notes hidden from players |
| 2.2 | ✅ **NPCs** | `npc(id, campaign_id, name, title, status[ALIVE/DEAD/UNKNOWN], description, gm_notes, visibility)` | GM-authored; players see a public view. Linked to a location ✅. Still to add: portraits (after 3.2) |
| 2.3 | ✅ **Quests** | `quest(id, campaign_id, title, status[ACTIVE/COMPLETED/FAILED], reward, description, gm_notes, visibility, giver_npc_id, location_id)` | Hidden quests use `visibility = GM_ONLY` instead of a HIDDEN status. Still to add: objectives checklist, several NPCs/locations per quest |
| 2.4 | ✅ **Visibility rule** | Shared `Visibility {PUBLIC, GM_ONLY}` + service helper | Reused by 2.1–3.x |
| 2.5 | ✅ **Search** | Postgres full-text plus plain-text match across sessions, quests, NPCs, locations and characters; results jump to the item | Still to add: a GIN index if campaigns get large, search across all my campaigns |

## Phase 3: World building

| # | Feature | Notes |
|---|---|---|
| 3.1 | ✅ **Locations & regions** | Self-referencing `location(parent_id)` tree with types; NPCs link to it (quests will too) |
| 3.2 | 🔨 **Image uploads** | Built in the tabletop branch (M2) behind a `StorageService` interface; local disk first, S3-compatible later (X.11). Then reused for NPC portraits, character portraits, location images and handouts |
| 3.3 | 🔨 **Maps** | Built in the tabletop branch (M2). A map can link to a location. 💡 Pins on a map linking to child locations, NPCs and notes |
| 3.4 | **Lore entries & links** | Generic wiki pages with `[[links]]` between entities, and a markdown editor shared by every long text field |
| 3.5 | **Factions & organisations** | Name, goals, members (NPCs, characters), reputation with the party, GM notes, visibility |
| 3.6 | **Items & magic items (campaign)** | Unique items in the world: who holds it, where it is, its history. Feeds party loot (7.3) |
| 3.7 | 💡 Relationship graph | NPC ↔ NPC / faction edges, visualized |
| 3.8 | 💡 Timeline & in-world calendar | Sessions and events on the campaign's own calendar; custom months and weekdays |

## Phase 4: Live play

| # | Feature | Notes |
|---|---|---|
| 4.1 | ✅ **Dice roller** | Server-side parser and roller (`1d20+5`, `2d20kh1`, `4d6kh3`, `d%`). Version 2 in the tabletop branch: several rolls per command, `3x`, inline `[[ ]]`, d2 and d12, visual dice, tray, advantage toggles |
| 4.6 | ✅ **Live session** | Started from a session log entry. Real-time chat over STOMP/WebSocket, `/roll`, `/gmroll`, `/note` (private), `/pubnote` (summary), `/dmnote` (GM notes) |
| 4.7 | 🔨 **Live tabletop** | Shared map with numbered tokens (P1 / N1 / E1), collapsible Players / NPCs / Enemies panel, chat dock, hidden tokens, enemy HP and conditions, pings, "look here", whispers, emotes, speak-as. See [LIVE_TABLETOP_PLAN.md](LIVE_TABLETOP_PLAN.md) |
| 4.3 | **Initiative tracker** | In the tabletop's left panel: roll initiative for tokens, sort, current turn highlighted on the map, round counter, condition durations, "end turn" for players |
| 4.8 | **Grid & measuring** | Square grid (hex later), cell size and offset fitted to the map, snapping, scale (5 ft per square), ruler, area shapes (cone, circle, line, cube), token sizes (the size column exists from 4.7) |
| 4.9 | **Fog of war** | The GM reveals and hides areas by hand; players see only revealed areas |
| 4.10 | **Drawing & text on the map** | Freehand, shapes and text; GM-only or shared; clear all |
| 4.11 | **Custom token images** | Upload a token picture (reuses 3.2) or use the character's or NPC's portrait; a border colour per group keeps the P / N / E coding |
| 4.12 | **Handouts** | The GM shows an image or text to everyone or to chosen players during a session; kept in a handouts list afterwards |
| 4.13 | **Safety tools** | Lines and veils set in session zero (shown to the table), and an anonymous X-card button in the live view that only tells the GM "someone tapped it" |
| 4.14 | **Session chat log & recap** | Read a past live session's chat and rolls from its session log entry; draft the summary from its `/pubnote` lines |
| 4.2 | (moved to 6.2) | Encounters and monsters are part of the compendium phase |
| 4.4 | 💡 AI helpers | Draft an NPC, a tavern, a session recap or loot with an LLM, always as a draft the GM edits |
| 4.5 | (moved) | PDF export is 7.8; notifications are 7.2 |
| 4.15 | 💡 Dynamic lighting & vision | Walls, doors, light sources, darkvision |
| 4.16 | 💡 Ambient audio | GM playlists that play for everyone |
| 4.17 | 💡 3D dice | Optional physics dice on top of the 2D dice |
| 4.18 | **Voice channel link** | A Discord or other voice link on the campaign, one click from the live view. Built-in voice and video is not planned |

## Phase 5: Characters

| # | Feature | Notes |
|---|---|---|
| 5.1 | **Character sheet** | Abilities, saves, skills, AC, HP (current, max, temporary), speed, proficiencies, attacks, features and traits, inventory, currency, notes, portrait (3.2). Built for the chosen game system (see Open decisions) |
| 5.2 | **Click to roll** | Skills, saves, attacks and damage roll straight into the live chat, using the roll mode and advantage toggles; crits double damage dice |
| 5.3 | **Spells** | Spell list, prepared spells, slots per level with use and recover |
| 5.4 | **Play tracking** | Death saves, conditions, exhaustion, short and long rests (recover HP dice, slots, features), inspiration |
| 5.5 | **Levelling up** | Level, XP, hit points per level, new features; history of changes |
| 5.6 | **Token link** | The player's token uses the sheet's HP and conditions; damage on the map updates the sheet |
| 5.7 | **Party view for the GM** | AC, HP, passive Perception / Insight / Investigation, spell save DC and conditions of every character on one screen |
| 5.8 | 💡 Sheet sharing & print | Share a read-only sheet; print or PDF (with 7.8) |

## Phase 6: Compendium & encounters

| # | Feature | Notes |
|---|---|---|
| 6.1 | **SRD content** | Monsters, spells, items, conditions and rules from the System Reference Document, which is released under CC-BY-4.0: it may be included with the attribution line it requires. Content outside the SRD is not included |
| 6.2 | **Monster stat blocks** | Clickable attacks, saves and abilities that roll into chat; HP rolled or average when added |
| 6.3 | **Encounter builder** | Pick monsters, see the difficulty for this party's size and level, save it, then drop the whole encounter onto a map as numbered enemy tokens (4.7) and into initiative (4.3) |
| 6.4 | **Homebrew** | Create and edit monsters, items and spells per campaign; copy and change an SRD entry |
| 6.5 | **Rules lookup** | Search the compendium from the live view; link entries in chat and in notes |

## Phase 7: Running the campaign

| # | Feature | Notes |
|---|---|---|
| 7.1 | **Scheduling** | Next session date and time (time zones), availability polls, RSVP, calendar export (`.ics`), shown on the dashboard |
| 7.2 | **Notifications** | In-app notification list and optional email: session reminders, invites, new handouts, mentions in chat, "your turn" |
| 7.3 | **Party loot & inventory** | Shared treasure and items, who carries what, split coins |
| 7.4 | **XP & milestones** | Award XP or milestone levels to the party or one player, with history |
| 7.5 | **Player journals** | Each player's own notes between sessions: private, or shared with the table |
| 7.6 | **Campaign lifecycle** | Archive or complete a campaign (read-only), transfer ownership, duplicate a campaign as a template |
| 7.7 | **"Since last session"** | A feed of what changed (new quests, NPCs met, loot) to read before playing |
| 7.8 | **Export & backup** | Export a campaign as JSON (and import it back), and print or PDF parts of it (session log, NPCs, sheets) |
| 7.9 | **Session zero** | House rules, tone, safety settings (4.13) and expectations in one page the players accept |
| 7.10 | 💡 Campaign templates | Start from a template (one-shot, sandbox, published-style adventure skeleton) |

## Phase 8: Accounts & community

| # | Feature | Notes |
|---|---|---|
| 8.1 | **Password reset by email** | Needs an email service (X.12). Signed, short-lived reset links |
| 8.2 | **Email verification & change email** | Verify on sign-up and on change; required before sending invites by email |
| 8.3 | **Sign out everywhere & sessions** | Refresh tokens (X.7) so a password change can end other sessions |
| 8.4 | **Sign in with Google / Discord** | OAuth on top of username and password |
| 8.5 | 💡 Two-factor sign-in | Authenticator app codes |
| 8.6 | **Profile** | Avatar (3.2), pronouns, time zone (used by 7.1) |
| 8.7 | **Delete my account & download my data** | Required by privacy law in many places; decide what happens to campaigns the user owns (transfer or delete) |
| 8.8 | **Invite by email or link** | Besides codes; a join link that works after sign-up |
| 8.9 | **Onboarding** | A first-run guide: create or join a campaign, make a character, try `/roll` |
| 8.10 | 💡 Looking for group | Public campaign listings players can apply to |

## Phase X: Platform (ongoing)

| # | Item | Priority |
|---|---|---|
| X.1 | ~~Untrack `application-prod.properties`, read config from env vars~~ ✅ done (the file was empty; no secret to rotate) | — |
| X.2 | ~~Delete the leftover character WIP files so `npm run build` passes~~ ✅ done | — |
| X.3 | ✅ GitHub Actions: `mvn test` (Postgres service container) + `npm ci && npm run lint && npm run build` | High |
| X.4 | Testcontainers for integration tests (removes the dependency on a hand-run local DB) | High |
| X.5 | Vitest + Testing Library for the frontend; first tests on AuthContext, the forms, and the tabletop's pure logic (coordinates, dice parsing for display) | High: the tabletop is the first large frontend feature |
| X.6 | Dockerfiles for backend and frontend; compose runs the full stack | Medium |
| X.7 | Refresh tokens / httpOnly cookie; login rate limiting; case-insensitive usernames | High: a 1-hour token logs players out mid-session |
| X.8 | Data fetching: adopt TanStack Query once there are more screens (caching, invalidation) | Low |
| X.9 | Shared UI kit: use `ui/Button`, `ui/Input` and `ui/Card` consistently (many inline-styled inputs today) | Medium |
| X.10 | End-to-end browser tests (Playwright) for sign-in, campaign, live session and tabletop flows | Medium |
| X.11 | Object storage (S3-compatible) for images, image thumbnails and compression, per-campaign storage quotas | Medium (after M2 of 4.7) |
| X.12 | Email service (transactional email for 8.1, 8.2, 7.2) | Medium |
| X.13 | Observability: structured logs, metrics, error tracking for backend and frontend, health dashboard | Medium |
| X.14 | Deployment: HTTPS, domain, production profile, database backups and a tested restore | High before real users |
| X.15 | Rate limiting on chat, rolls, pings and uploads | Medium |
| X.16 | WebSocket scaling: a broker relay (for example RabbitMQ) so more than one backend server can run | Low until needed |
| X.17 | Accessibility pass (keyboard, contrast, screen readers) and a phone/tablet pass across all pages | Medium |
| X.18 | Legal pages: terms, privacy policy, cookie notice, SRD attribution (6.1) | High before real users |
| X.19 | Admin tools: find and disable a user, handle abuse reports, see storage use | Low |
| X.20 | 💡 Translations (i18n) and an installable app (PWA) | Low |

---

## Open decisions

| Decision | Options | Recommendation | Blocks |
|---|---|---|---|
| Game system for sheets and the compendium | D&D 5e first, or system-agnostic | 5e first, with sheets built so other systems can be added later; the campaign already stores its system | Phase 5, Phase 6 |
| Hosting model | Self-hosted for your group, or a public service | Decide before X.14: a public service needs 8.x, X.12–X.15 and X.18 first | X.14, Phase 8 |
| Paid features | Free, or free with paid storage or features | Leave out until there are users; keep quotas (X.11) configurable | X.11 |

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
10. 🔨 **4.7 live tabletop** (with 3.2 uploads and 3.3 maps), on `feature/live-tabletop`. Add X.5 frontend tests as part of it.
11. **X.7 refresh tokens**: players must not be logged out in the middle of a session.
12. **4.3 initiative + 4.8 grid and measuring**: makes combat playable.
13. **Decide the game system**, then **5.1–5.4 character sheets with click-to-roll**, then 5.6 token link and 5.7 party view.
14. **6.1–6.3 compendium, stat blocks and encounter builder**.
15. **4.9 fog of war, 4.11 token images, 4.12 handouts, 4.13 safety tools, 4.14 chat log**.
16. **7.1 scheduling + 7.2 notifications** (with X.12 email), then the rest of Phase 7.
17. Before inviting people outside your group: **X.14 deployment, X.18 legal pages, 8.1–8.3, 8.7, X.13 observability, X.15 rate limiting**.

## Conventions for new features

- Backend package per feature under `campaign/<feature>/{controller,dto,entity,repository,service}`.
- Every campaign-scoped endpoint starts with `campaignService.getAccess(id, user)` and passes the
  role into the service. Permission rules live in the service and get unit tests.
- New Flyway migration per change (`V7__...`). Never edit or renumber one that has been applied
  outside your machine.
- List queries fetch-join whatever the response mapper reads.
- Frontend feature folder `features/campaign/<feature>/{components,services,types}`. API calls go
  through `api` and errors go through `getErrorMessage()`.
