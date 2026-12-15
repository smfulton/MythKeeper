# MythKeeper: Feature Map & Build Plan

_Companion to [CURRENT_STATE.md](CURRENT_STATE.md). Updated 2026-12-14._

Legend: ✅ done · 🔨 in progress · ⬜ planned · 💡 stretch

The phases are ordered by dependency. Each one ships a vertical slice: migration → entity/repo →
service with permission rules → controller → frontend service/types → UI → tests.

```
Phase 0  Foundation ───► Phase 1  Campaign core ───► Phase 2  Play content ───► Phase 3  World ───► Phase 4  Table tools
(auth, campaigns,        (roles, members, invites,   (sessions, NPCs,           (locations,         (initiative, dice,
 characters) ✅           dashboard, API docs)        quests)                    maps, lore links)   encounters, AI)
                                 │
                                 └──► Phase X  Platform (CI, Docker, tests, security), runs alongside every phase
```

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
| 3.2 | **Image uploads** | NPC portraits and maps. Start with local disk/S3-compatible storage behind a `StorageService` interface |
| 3.3 | **Maps** | A location can have a map image; 💡 pins linking to child locations |
| 3.4 | **Lore entries & links** | Generic wiki pages with `[[links]]` between entities |
| 3.5 | 💡 Relationship graph | NPC ↔ NPC / faction edges, visualized |
| 3.6 | 💡 Timeline | Sessions and events on an in-world calendar |

## Phase 4: Table tools

| # | Feature | Notes |
|---|---|---|
| 4.1 | ✅ **Dice roller** | Server-side parser and roller (`1d20+5`, `2d20kh1`, `4d6kh3`, `d%`) used by `/roll` and `/gmroll` |
| 4.6 | ✅ **Live session** | The GM starts it from a session log entry (or the next new one). Real-time chat over STOMP/WebSocket, dice, and notes: `/note` private (not even the DM), `/pubnote` to the table and the summary, `/dmnote` GM only and into the GM notes. Follow-ups: view a past session's chat, chat/roll on a 💡 virtual tabletop built on 3.3 maps, initiative (4.3) inside the live view |
| 4.2 | Encounters & monsters | Monster stat blocks, encounter = monsters + notes |
| 4.3 | Initiative tracker | Per-encounter turn order, HP, conditions. 💡 Live updates over WebSocket |
| 4.4 | 💡 AI NPC generator | Calls an LLM API to draft an NPC into the NPC form |
| 4.5 | 💡 PDF export, notifications | |

## Phase X: Platform (ongoing)

| # | Item | Priority |
|---|---|---|
| X.1 | ~~Untrack `application-prod.properties`, read config from env vars~~ ✅ done (the file was empty; no secret to rotate) | — |
| X.2 | ~~Delete the leftover character WIP files so `npm run build` passes~~ ✅ done | — |
| X.3 | ✅ GitHub Actions: `mvn test` (Postgres service container) + `npm ci && npm run lint && npm run build` | High |
| X.4 | Testcontainers for integration tests (removes the dependency on a hand-run local DB) | High |
| X.5 | Vitest + Testing Library for the frontend; first tests on AuthContext and the forms | Medium |
| X.6 | Dockerfiles for backend and frontend; compose runs the full stack | Medium |
| X.7 | Refresh tokens / httpOnly cookie; login rate limiting; case-insensitive usernames | Medium |
| X.8 | Data fetching: adopt TanStack Query once there are more screens (caching, invalidation) | Low |
| X.9 | Shared UI kit: use `ui/Button`, `ui/Input` and `ui/Card` consistently (many inline-styled inputs today) | Low |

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
9. ~~**4.1 + 4.6**: dice roller and live session~~ ✅ done. The virtual tabletop waits on maps (3.2 image uploads, 3.3 maps).

## Conventions for new features

- Backend package per feature under `campaign/<feature>/{controller,dto,entity,repository,service}`.
- Every campaign-scoped endpoint starts with `campaignService.getAccess(id, user)` and passes the
  role into the service. Permission rules live in the service and get unit tests.
- New Flyway migration per change (`V7__...`). Never edit or renumber one that has been applied
  outside your machine.
- List queries fetch-join whatever the response mapper reads.
- Frontend feature folder `features/campaign/<feature>/{components,services,types}`. API calls go
  through `api` and errors go through `getErrorMessage()`.
