# MythKeeper: Current State

_Last reviewed: 2026-12-20 · branch `feature/recently-deleted`_

This document describes what MythKeeper **actually does today**, how it is built, and which
known gaps remain. For what comes next, see [FEATURE_MAP.md](FEATURE_MAP.md).

---

## 1. Summary

| Area | Status |
|---|---|
| Accounts (register / login / JWT session) | ✅ Working |
| Campaigns (create, list, view, edit, delete) | ✅ Working |
| Campaign lifecycle (complete or archive: read-only for everyone until opened again; hand to another member; duplicate the settings and prepared world into a new campaign) | ✅ Working (under the campaign's name; put-away campaigns are listed apart) |
| Membership & roles (OWNER / DM / PLAYER) | ✅ Working: change role, remove member, leave |
| Invites (role + 1–30 day expiry, list, revoke; joined with the code, a link or a QR code, also by someone who has to sign up first) | ✅ Working |
| Player characters (create, list, edit, delete) | ✅ Working |
| Claimable characters (the GM prepares them; players claim, release; GM assigns, reserves, approves, locks) | ✅ Working (the Characters panel of a campaign) |
| Character sheets (a template of fields, formulas and roles for any game system; Basic and 5th Edition fantasy so far, chosen when a character is made and changeable later; read and edit a sheet, with calculated values; during a live session its die buttons roll into the chat, with advantage, damage and critical hits; hit points, slots, hit dice, death saves, conditions and other counts change straight on the sheet, with or without a live session, and short and long rests give back what the template says) | ✅ Working (**Character sheet** on a character's card) |
| Public IDs (random ids in links, API, live events and images; readable campaign links; same 404 for missing and forbidden) | ✅ Working |
| Session log (number, date, summary, GM notes, PUBLIC / GM_ONLY; the chat log of an entry played live, and a summary drafted from its public notes) | ✅ Working (its own page in the campaign) |
| NPCs (title, status ALIVE / DEAD / UNKNOWN, location, description, GM notes, visibility, search) | ✅ Working (its own page in the campaign) |
| Locations (nested tree, type, description, GM notes, visibility, NPCs here) | ✅ Working (its own page in the campaign) |
| Quests (status ACTIVE / COMPLETED / FAILED, reward, quest giver, location, GM notes, visibility, status tabs) | ✅ Working (its own page in the campaign) |
| Dashboard (live counts: campaigns, my characters, visible sessions, visible active quests) | ✅ Working |
| My Characters page (`/characters`, across all my campaigns, edit/delete in place) | ✅ Working |
| Header (per-page title, campaign name, breadcrumb back to Campaigns, browser tab title) | ✅ Working |
| On phones the menu slides over the page, from a button in the header; tablets start with the narrow menu | ✅ Working |
| While the server doesn't answer (it restarts with every update), a page that is loading says so, keeps trying and stays signed in; only a definite no from the server signs out | ✅ Working |
| Settings (`/settings`: change display name and password, light/dark theme) | ✅ Working |
| Recently deleted: a deleted NPC, quest, location or session log entry is kept 30 days; a GM brings it back with its old link, and what pointed at it points at it again (a quest's giver, what was placed in a location, sub-locations, journal entries). Not kept: an NPC's map tokens, its picture after a day, a session's chat log | ✅ Working (panel under Members, GMs only) |
| Sign-in throttling: after 5 wrong passwords for a username in 15 minutes it can't sign in (even with the right one) until they age out; 30 from one address stop that address. 429 with Retry-After | ✅ Working (the message shows on the login page) |
| Rate limits: chat and rolls, mentions and whispers, uploads, exports and imports, invite codes, password checks, sign-ups and reset links. 429 with Retry-After and a message saying when to try again | ✅ Working (numbers in FEATURE_MAP X.15; `app.rate-limits.*` changes them) |
| Errors and server status: a code with every server error, a crash page instead of a blank one, and `/admin` with the state of database, storage, disk and email and the errors of the last 30 days | ✅ Working (`/admin` for the usernames in `app.admin.usernames`) |
| Forgot password: a single-use link by email (30 minutes) sets a new one and signs out every device; the same answer whether or not the address has an account | ✅ Working ("Forgot your password?" on the login page; needs email set up) |
| Campaign search (sessions, quests, NPCs, locations, characters; jump to the result) | ✅ Working (on the campaign's overview) |
| What's new since the last session (new and changed sessions, quests, NPCs, places; handouts given; loot; awards; others' shared journal entries) | ✅ Working (under the search on the campaign page) |
| Export a campaign as a JSON file and import it as a new campaign; print or save as PDF the session log, quests, NPCs and places | ✅ Working (Export and Print on the campaign page, Import on the campaigns page) |
| Session zero (tone, house rules and expectations a GM writes; each member accepts it, and a change asks again) | ✅ Working (above the lines and veils on the campaign page) |
| Live session (`/c/{id}/{name}/live`: real-time chat over WebSocket, drawn dice, a dice tray, `/roll` `/gmroll` `/selfroll`, inline `[[rolls]]`, whispers, emotes, speak as a character or NPC, private / public / DM notes) | ✅ Working: the GM starts it from the overview's banner or **Play live** on a session log entry |
| Live tabletop (maps, tokens) | 🔨 In progress on `feature/live-tabletop`: milestones 1 (dice and chat 2.0), 2 (map uploads: a GM-only Maps panel in the campaign) and 3 (the tabletop screen: party panel, shared map with pan and zoom, chat dock) done; see [LIVE_TABLETOP_PLAN.md](LIVE_TABLETOP_PLAN.md) |
| Party view (the live page's left panel: defense, hit points, summary and conditions of every character for the GM, of their own for a player, from the sheets of any system; damage, healing, conditions and a rest for the whole party) and tokens that show their character's sheet | ✅ Working |
| Fog of war (per map, off until a GM turns it on; the GM reveals and hides with a rectangle or a brush; tokens in the fog, their turns and what a GM points at there are kept on the server, but the map picture is only covered in the player's browser) | ✅ Working (the live page's **Fog of war** button) |
| Token pictures (one per character or NPC, shown on all its tokens and on its card; enemies get theirs on the map, alone or together; a player can load only those of tokens they may see) | ✅ Working (the round picture on the cards and in the live page's left panel) |
| Handouts (a picture, a text or both that the GM shows to everyone or to chosen players; opens on their live page and stays in their list; can be taken back) | ✅ Working (the live page's **Handouts** button and the campaign's Handouts panel) |
| Drawing on the map (pen, highlighter, shapes and text in a color of one's own; an eraser for parts: GMs everything, players their own; undo; GM-only drawings; hidden by the fog) | ✅ Working (the live page's pencil) |
| Table screen (`/screen#CODE`: the live table on a TV for everyone in the room, opened with a GM's private link and without signing in; map, initiative, public dice, one handout; the GM's switches and a curtain) | ✅ Working (the live page's screen button) |
| My dice (how my rolls look on a table screen: style, color, number color, twelve ready-made) | ✅ Working (Settings) |
| Safety tools (lines and veils everyone reads and may add to; an X-card on the live page that tells the GMs only "someone tapped it") | ✅ Working (the live page's **X** and shield buttons and the campaign's Lines and veils panel) |
| Schedule (planned sessions in each reader's own time zone, who is coming, polls for a date, a calendar file) | ✅ Working (the campaign's Schedule panel, and Next Sessions on the dashboard) |
| Party loot (a shared stash, what each character carries of it, money in the campaign's own kinds, splitting it, treasure the GMs prepare in secret, a log) | ✅ Working (the campaign's Party Loot panel, and the gem button at the live table) |
| XP and milestones (each campaign advances by XP or by milestones; GMs award XP, each or split, or levels, with a reason; everyone sees the history; an award can be taken back) | ✅ Working (the campaign's Advancement panel) |
| Player journals (every member's own entries between sessions, private or shared with the table, optionally about a session) | ✅ Working (the campaign's Journals panel) |
| Notifications (session reminders, schedule changes, handouts, mentions, your turn, new members; each person chooses which, and by email if the server has a mail server and they confirmed their address) | ✅ Working (the bell on every page, and Settings). Email was only tried with a fake mail server |
| Creature sizes (Tiny to Gargantuan on characters, NPCs and enemies; their tokens start with it; the GM resizes a token and puts it back) | ✅ Working |
| Encounters | ⛔ Not started |
| API docs (Swagger) | ✅ springdoc 3.2: Swagger UI at `/swagger-ui.html`, with JWT "Authorize" |
| Docker / CI | 🟡 GitHub Actions (`.github/workflows/ci.yml`) runs backend tests on PostgreSQL 16 plus frontend lint and build on every PR. `docker-compose.yml` runs Postgres only. |
| Tests | 🟡 768 backend tests (unit tests, the context-load test, a check that no request or response uses a database id, and search, live-message visibility, session chat log, fog of war, token pictures, handouts, the safety tools' anonymity, the schedule, the party loot, XP and milestones, journals, the campaign lifecycle and its read-only guard, what's new since the last session, campaign export and import, session zero, password reset, sign-in throttling, notifications and their emails, simultaneous-claim, simultaneous-loot, simultaneous-damage, public-id, character-sheet, and creature-size, sheet and token-link migration tests that run on PostgreSQL); 247 frontend unit tests (Vitest) for reset links, session zero, campaign files and printing, what's new, campaign status, journals, XP and milestones, the party loot, the session chat log and recap, sheet formulas, the party view, what a sheet can roll and the 5th Edition sheet (the same JSON cases as the backend), the tabletop's logic, initiative, grid and measuring, fog of war, token pictures, campaign links, character grouping and the API client's token renewal. No component tests yet |

---

## 2. Architecture

```
┌──────────────────────────┐   HTTP + JSON   ┌───────────────────────────────┐   JDBC   ┌──────────────┐
│ React 19 + Vite (5173)   │ ──────────────► │ Spring Boot 4.1 (8080)        │ ───────► │ PostgreSQL 16│
│ Tailwind 4, Axios        │  Bearer JWT     │ Security · JPA · Flyway       │          │ (Flyway V1-6)│
└──────────────────────────┘                 └───────────────────────────────┘          └──────────────┘
```

### Backend (`backend/`)

Java 21, Spring Boot **4.1.0** (WebMVC, Security, Data JPA, Validation, Flyway, Actuator),
jjwt 0.12.6, Lombok. The packages are organized by feature, and each feature has
controller → service → repository → entity layers:

```
com.seanfulton.MythKeeper
├── auth/        AuthController, AuthService, JwtService, JwtAuthenticationFilter
├── user/        UserController (/me), UserService, EmailConfirmationService, User entity
├── notification/ The bell's list, what each person wants to hear about, reminders and emails (listens to campaign/event)
├── campaign/    Campaign, CampaignMember, CampaignInvite + controllers/services
│   └── character/   PlayerCharacter CRUD, claiming and its settings (nested under a campaign)
│       └── sheet/   Sheets: engine/ (Formula, CompiledTemplate, SheetValues; no database), templates, the sheet API
│   └── map/         Map images (upload, list, image, rename, delete)
│   └── handout/     Handouts and who was shown them
│   └── safety/      Lines, veils and the X-card (who did it is never passed in, stored or logged)
│   ├── loot/        The party's stash, what characters carry of it, currencies, prepared treasures and the log
│   ├── advancement/ XP, milestone levels and the history of awards
│   ├── journal/     Members' own journal entries, private or shared
│   └── schedule/    Planned sessions, answers, polls for a date and the .ics file
└── common/      SecurityConfig, CorsConfig, HealthController, exceptions + GlobalExceptionHandler
    └── mail/        Mailer: plain-text email over SMTP; off until configured
    └── storage/     StorageService (local disk under app.storage.dir), ImageInspector, file clean-up after commit
```

**Authorization model.** Every campaign-scoped request goes through
`CampaignService.getAccess(campaignId, user)`. It returns the campaign **and** the caller's role, or
throws the same 404 whether the campaign doesn't exist or the caller isn't a member. Services enforce
the action rules:

| Action | OWNER | DM | PLAYER |
|---|:-:|:-:|:-:|
| View campaign, members, characters | ✅ | ✅ | ✅ |
| Edit campaign details | ✅ | ✅ | ❌ |
| Create / list / revoke PLAYER invites | ✅ | ✅ | ❌ |
| Create / revoke DM invites | ✅ | ❌ | ❌ |
| Change a member's role (DM ↔ PLAYER) | ✅ | ❌ | ❌ |
| Remove a member | ✅ anyone but self | ✅ players only | ❌ |
| Leave the campaign | ❌ (delete it instead) | ✅ | ✅ |
| Delete campaign | ✅ | ❌ | ❌ |
| Create a character | ✅ unclaimed, or for any member | ✅ same | ✅ for themselves, within the limit, unless the GM turned it off |
| Claim a character | ❌ (assign it instead) | ❌ (assign it instead) | ✅ unclaimed ones, within the limit |
| Release a character | ✅ any | ✅ any | ✅ own, unless claims are locked |
| Assign or reserve a character, answer claims, change the claim settings | ✅ | ✅ | ❌ |
| See PUBLIC sessions | ✅ | ✅ | ✅ |
| See GM_ONLY sessions and GM notes | ✅ | ✅ | ❌ (GM_ONLY reads as 404) |
| Log, edit, delete sessions; draft a summary from the public notes | ✅ | ✅ | ❌ |
| Read the chat log of a session played live | ✅ what a GM reads live | ✅ same | ✅ PUBLIC sessions, what they read live |
| See PUBLIC NPCs | ✅ | ✅ | ✅ |
| See GM_ONLY NPCs and NPC GM notes | ✅ | ✅ | ❌ (GM_ONLY reads as 404) |
| Add, edit, delete NPCs | ✅ | ✅ | ❌ |
| See PUBLIC locations | ✅ | ✅ | ✅ (a PUBLIC place under a GM_ONLY one hangs off the nearest visible ancestor) |
| See GM_ONLY locations and location GM notes | ✅ | ✅ | ❌ (GM_ONLY reads as 404; an NPC there shows no location) |
| Add, edit, move, delete locations | ✅ | ✅ | ❌ |
| See PUBLIC quests | ✅ | ✅ | ✅ (a GM-only quest giver or location is left out) |
| See GM_ONLY quests and quest GM notes | ✅ | ✅ | ❌ (GM_ONLY reads as 404) |
| Add, edit, delete quests | ✅ | ✅ | ❌ |
| See a handout and its picture | ✅ any | ✅ any | ✅ only those they were shown (others read as 404) |
| Add, edit, show, take back, delete handouts; see who has one | ✅ | ✅ | ❌ |
| See lines and veils and add one (nobody can find out who did); tap the X-card | ✅ | ✅ | ✅ |
| Change and delete lines and veils; see that the X-card was tapped | ✅ | ✅ | ❌ |
| See the schedule, answer for oneself, get the calendar file | ✅ | ✅ | ✅ |
| Plan, change and cancel sessions; start, change, delete and decide polls | ✅ | ✅ | ❌ |
| See the party's stash, what every character carries, and the loot log | ✅ | ✅ | ✅ |
| Change the stash, split its money | ✅ | ✅ | ✅ |
| Take from or add to what a character carries | ✅ any | ✅ any | ✅ own only; may give to any character someone plays |
| Name currencies; prepare, see and give out treasure; GM notes on items | ✅ | ✅ | ❌ (a treasure and what is in it read as 404) |
| See every character's level and XP, and the awards | ✅ | ✅ | ✅ |
| Choose XP or milestones; award XP or levels; take an award back | ✅ | ✅ | ❌ |
| Write journal entries; change and delete one's own | ✅ | ✅ | ✅ |
| Read others' journal entries | ✅ shared only | ✅ shared only | ✅ shared only (private ones read as 404, also for GMs) |
| Edit a character or its sheet | ✅ any | ✅ any | ✅ own only |
| See a character's whole sheet | ✅ any | ✅ any | ✅ own and unclaimed ones; of others only the profile and the fields the template marks public |
| See hit points in numbers on a character's token, and its line in the party view | ✅ any | ✅ any | ✅ own only; of others "bloodied" or "down", and conditions the sheet makes public, on visible tokens of the shown map |
| Roll from a character's sheet (live session running) | ✅ any | ✅ any | ✅ own only |
| Count on a character's sheet, spend hit dice and take rests (live session or not) | ✅ any | ✅ any | ✅ own only |
| Delete a character | ✅ any | ✅ any | ✅ own, if they also made it |

**Transactions.** `spring.jpa.open-in-view=false`, and the services are `@Transactional(readOnly = true)`
at class level, with `@Transactional` on writes. Lists use fetch joins / `@EntityGraph` so they don't
run N+1 queries.

**Public IDs.** Every row users can see extends `PublicEntity` and has a random 12-character `public_id`
(`common/publicid`). Responses, events, topics and links use only that. A path variable, request
parameter or body field marked `@PublicId(Npc.class) Long npcId` takes the public id and arrives as the
database id, or as one that no row has, so services check access first and then answer 404 as usual.
Users are known by username. `NoDatabaseIdsTest` fails when an endpoint shows or takes a numeric id,
and `EveryAddressTest` when a real answer holds one, or tells an outsider that something exists. Keep ids out of error messages.

**Errors.** All errors return `{"message": "..."}` (`ApiError`), with these status codes:
400 for validation, malformed JSON, a bad path value, or a broken business rule; 401 for bad credentials or a
missing/invalid token; 403 for something you can see but may not change; 404 when not found or not visible to you; 405 when the method is not
supported; 409 for duplicates; 500 for anything else, which is also logged.

### Frontend (`frontend/`)

React 19, TypeScript 6, Vite 8, Tailwind CSS 4 (class-based dark mode), React Router 6, Axios,
lucide-react. The folders mirror the backend features:

```
src/
├── api/client.ts            Axios instance (VITE_API_URL), JWT header, 401 → /login, getErrorMessage()
├── contexts/AuthContext.tsx user/token/loading, login(), logout(); restores session from localStorage
├── contexts/PageTitleContext.tsx  lets a page set the header title (usePageTitle)
├── contexts/CampaignMenuContext.tsx  tells the left menu which campaign is open (useShowInMenu, useLoadForMenu)
├── index.css                the shared looks: btn (btn-primary, btn-secondary, btn-danger, btn-sm, btn-xs), field, card
├── theme/ThemeProvider.tsx  light/dark, persisted; public/theme.js sets it before the first paint
├── components/              layout (AppLayout, Header + pageTitles route table, Sidebar, AuthLayout), route guards, ui/*
└── features/
    ├── auth/                Login, Register pages + authService
    ├── users/               Dashboard (live stats) and Settings pages + userService (/me, /me/summary, /me/characters, profile, password)
    ├── notifications/       NotificationBell (in the header), NotificationSettingsSection (in Settings), useNotifications (its own connection)
    ├── characters/          MyCharacters page (/characters)
    └── campaign/
        ├── pages/           CampaignDashboard (/campaigns), CampaignWorkspace (every page of a campaign but the live table and the sheets; opened pages stay mounted, hidden, so drafts survive)
        ├── utils/           campaignPaths: builds every campaign, live and item link; campaignSections: the campaign's pages
        ├── components/      CampaignMenu (the open campaign's pages in the left menu), CampaignDetailsForm, CampaignCard, CampaignForm, JoinCampaignForm, CampaignMembers, CampaignInvitePanel
        ├── characters/      CampaignCharacters panel, CharacterCard, CharacterForm, CharacterGmControls, CharacterSettingsForm, characterApi, types
        │   └── sheet/       CharacterSheet (the sheet itself: on CharacterSheetPage, and in the live table's SheetPanel beside the map), SheetFieldView / SheetFieldInput, RollButton / FieldRoll / SheetRollBar (rolling into the live chat), PlayControls and RestForm (counting during play, rests), formula, sheetMath (as on the server) and rolls, ChangeTemplateForm, sheetApi
        ├── services/        campaignService
        └── types/           campaign.ts (+ PlayerCharacter.ts re-export)
```

Routes: `/login` and `/register` (public; signed-in users are redirected), then `/` → `/dashboard`,
`/campaigns`, `/c/:campaignId/:slug?` (the campaign's overview), `/c/:campaignId/:slug/:section` (one of its pages; `campaignSections.ts`
lists them, in the menu's order), `/c/:campaignId/:slug/{sessions|quests|npcs|locations|characters}/:itemId`
(that page, scrolled to the item; picking a search result goes there), `/c/:campaignId/:slug/live`,
`/c/:campaignId/:slug/characters/:characterId/sheet`, `/characters`, `/settings`, and `*` → Not Found (all protected; signing in returns to the link). The slug
is the campaign's name, only for reading: a missing or old one is replaced in the address bar.

---

## 3. REST API (base `/api/v1`)

All routes need `Authorization: Bearer <jwt>`, except `/auth/**`, `/api/health` and `/actuator/health`.
Every `{id}` below, and every id in a body, is a public id (text).

| Method | Path | Notes |
|---|---|---|
| POST | `/auth/register` | `{username, email, password(≥8), displayName}` → **201** `UserResponse` |
| POST | `/auth/login` | 429 with `Retry-After` (seconds) after 5 wrong passwords for this username (any case, existing or not) or 30 from this address within 15 minutes, until they age out; a sign-in that works clears its username's. `{username, password}` → `{token, user, expiresIn}`. The access token lasts 15 minutes; a 30-day refresh token comes as the httpOnly `mk_refresh` cookie (path `/api/v1`) |
| POST | `/auth/refresh` | Uses the cookie → a new `{token, user, expiresIn}`, and rotates the cookie. 401 when the sign-in has expired or was revoked. Reusing a rotated token after 30 s signs that sign-in out (theft); within 30 s it just returns a token (two tabs) |
| POST | `/auth/password-reset` | `{email}` → **202** whether or not the address (any case) has an account; the link is emailed afterwards, at most one a minute and five a day per account. 409 when this server doesn't send email |
| POST | `/auth/password-reset/confirm` | `{token, newPassword(≥8)}` → **204**: the link's token works once, for 30 minutes. Signs out every device and confirms the email address. 400 when the link no longer works |
| POST | `/auth/logout` | Revokes the cookie's sign-in and clears the cookie → **204** |
| GET | `/users/me` | Current user |
| PUT | `/users/me` | `{displayName, timeZone?}` → the updated user. `timeZone`: an IANA name for times in emails; left out stays, `""` clears. The username can't be changed |
| PUT | `/users/me/password` | `{currentPassword, newPassword}` → **204**. Wrong current password, same password, under 8 characters or over 72 bytes → 400 (not 401, so the client doesn't log out). Every other device is signed out at once. The cookie, if sent, keeps this device signed in |
| GET | `/users/me/devices` | Where I am signed in: `[{id, name, signedInAt, lastSeenAt, current}]`, this device (told by the cookie) first, then the last used. `name` like "Firefox on Windows", or null; `lastSeenAt` is the last renewal, so up to 15 minutes old |
| DELETE | `/users/me/devices/{id}` | Signs that device out at once → **204**; 404 when it isn't mine or isn't signed in |
| DELETE | `/users/me/devices?keepThis=` | Signs out everywhere (and clears the cookie), or with `keepThis=true` everywhere but here → **204** |
| GET | `/campaigns/{id}/search?q=` | 2–100 characters, up to 30 results `{kind, id, title, detail, snippet, visibility}`. Full-text (English stemming) or plain-text match, every word must match; exact and prefix title matches rank first. Players never search GM-only items or GM notes |
| GET, PUT | `/users/me/first-steps` | The checklist for new people: `{hidden, gm, campaign, steps: [{kind, done}]}`; PUT `{hidden}` skips it or brings it back |
| GET | `/users/me/summary` | `{campaigns, characters, sessions, activeQuests, charactersToPick, nextSessions, pollsToAnswer}`. `nextSessions`: at most 5 planned sessions, soonest first, with the caller's own `answer`. `pollsToAnswer`: polls with a date still to come that the caller hasn't answered. `charactersToPick` lists campaigns `{campaignId, campaignName}` where the user has no character and could claim one. Sessions and quests count GM_ONLY items only where the user is OWNER/DM |
| GET | `/users/me/notifications` | `{unread, notifications: [{id, kind, campaignId, campaignName, createdAt, read, title, startsAt, who, text, sessionId}]}`, the newest 100, newest first, only those the caller may still see |
| POST | `/users/me/notifications/read` | `{ids}` → the list. Ids that aren't the caller's own are ignored |
| GET | `/users/me/notification-settings` | `{emailAvailable, email, emailConfirmed, levels}`; `levels`: OFF / APP / EMAIL for REMINDERS, SCHEDULE, HANDOUTS, MENTIONS, TURNS and MEMBERS |
| PUT | `/users/me/notification-settings` | `{levels}` with those to change. EMAIL without a confirmed address → 409 |
| POST | `/users/me/email-code` | `{timeZone?}` → **204**; emails a code to the caller's address. Once a minute and 5 a day → 429; already confirmed, or no mail server → 409 |
| POST | `/users/me/email-code/confirm` | `{code}` → the notification settings. Wrong, over 30 minutes old or after 5 wrong tries → 400 |
| GET | `/users/me/email` | `{email, confirmed, available, newEmail}`; `available`: this server sends email; `newEmail`: the address being changed to, while its code works |
| POST | `/users/me/email` | `{newEmail, password}` → **202** and the above; emails a code to the new address, under the same limits as `/email-code`. Wrong password or the same address → 400; used by another account (any case), or no mail server → 409 |
| POST | `/users/me/email/confirm` | `{code}` → the above, with the new address, confirmed. Tells the old address if it was confirmed, and ends password reset links sent to it |
| DELETE | `/users/me/email/change` | Drops the change → the above |
| GET | `/users/me/export` | My data as a ZIP: `my-data.json`, and `campaigns/N-name.mythkeeper.json` for each campaign I own |
| GET | `/users/me/deletion` | `{mustHandOver, willDelete}`, each `[{id, name, otherMembers}]`: the campaigns I own that others are in, and those that would go with my account |
| POST | `/users/me/delete` | `{password, campaignIds}` → **204**, and clears the cookie. Wrong password → 400; others are in a campaign I own, or `campaignIds` aren't exactly `willDelete` → 409 |
| GET | `/users/me/admin` | `{admin}`: whether I may see the status page |
| POST | `/client-errors` | No sign-in. `{type, message, stack, page}` → **201** `{code}`. 30 in 10 minutes from one address → 429 |
| GET | `/admin/status`, `/admin/status/email` | Admins only (404 for others, as for all of `/admin`). Database, storage, disk, errors in the last day; whether the mail server lets us in |
| GET | `/admin/errors`, `/admin/errors/by-code/{code}` | Kinds of error in the last 30 days, the latest first, at most 100; the one behind a code (any case, dash or not) |
| DELETE | `/admin/errors/{id}` | Forgets one kind → **204** |
| GET | `/users/me/characters` | The user's characters in campaigns they still belong to, with `campaignName` |
| GET | `/campaigns` | Campaigns I belong to, each with **my** `role` |
| POST | `/campaigns` | Create; the creator becomes OWNER |
| GET | `/campaigns/{id}` | Member only |
| PUT | `/campaigns/{id}` | OWNER/DM |
| DELETE | `/campaigns/{id}` | OWNER; cascades members, invites, characters |
| PUT | `/campaigns/{id}/status` | OWNER; `{status: ACTIVE|COMPLETED|ARCHIVED}`. During a live session → 409. Campaign responses carry `status` and `statusChangedAt` |
| POST | `/campaigns/{id}/transfer` | OWNER; `{username}` of another member → they are OWNER, the caller DM. Not a member → 404 |
| POST | `/campaigns/{id}/duplicate` | OWNER/DM; `{name?}` → **201**, a new ACTIVE campaign of the caller's with the settings, locations, NPCs (no pictures), quests (all ACTIVE), lines and veils and currencies |
| GET | `/campaigns/{id}/deleted` | OWNER/DM. `[{id, kind (NPC/QUEST/LOCATION/SESSION), title, detail, deletedBy, deletedAt, keptUntil}]`, newest first, the last 30 days. `POST …/deleted/{itemId}/restore` → `{id, kind, title, note}` (404 once gone; a session whose number was taken gets the next one, said in `note`). `DELETE …/deleted/{itemId}` → 204, for good |
| GET | `/campaigns/{id}/session-zero` | Member. `{tone, houseRules, expectations, version (0: not written), updatedAt, updatedBy, myAcceptedVersion, myAcceptedAt, members}`; `members` (`[{username, displayName, role, acceptedVersion, acceptedAt}]`) for GMs only, null for players |
| PUT | `/campaigns/{id}/session-zero` | OWNER/DM. `{tone, houseRules, expectations, version, askAgain?}` (texts up to 20,000). 409 when `version` isn't the current one. A change raises the version (everyone is asked again) unless `askAgain` is false; the same text changes nothing. Sends `SESSION_ZERO_CHANGED` |
| POST | `/campaigns/{id}/session-zero/accept` | Member. `{version}`; 409 when nothing is written or it changed since |
| GET | `/campaigns/{id}/export` | OWNER/DM. The campaign as a file (`attachment`, `<name>.mythkeeper.json`): `{format: "mythkeeper-campaign", version: 1, exportedAt, campaign: {settings}, locations, npcs, quests, sessions, characters (with template key and sheet values), safety, currencies}`, GM notes included; `key`s link things inside the file. No members, uploads, loot holdings, schedule or journals |
| POST | `/campaigns/import` | Any user. That file becomes a new campaign of theirs (201, the campaign); characters unclaimed. 400 for another format, a newer version, keys that lead nowhere, a place inside itself, repeated session numbers or currencies; nothing is made then |
| POST | `/campaigns/sample` | Any user. My sample campaign, made now if I have none (200, the campaign, `sample: true`). Its text, maps and pictures are in `resources/sample/`; `SampleCampaignService` imports the file and adds the rest through the normal services. A copy or an export of it is a normal campaign |
| GET | `/campaigns/{id}/since-last-session` | Member; `?since=` (ISO-8601, within a year) optional. `{since, lastSession: {id, number, title}?, changes: [{kind: SESSION|QUEST|NPC|LOCATION|HANDOUT|LOOT|AWARD|JOURNAL, id?, title, detail?, isNew, at}], more}`, newest first, at most 100. Default since: the end of the last live session, else 14 days ago. What the reader may see only; handouts only those shown to a player; journal entries others shared |
| (any change) | `/campaigns/{id}/**` | While COMPLETED or ARCHIVED: **409** for members (`ReadOnlyCampaignGuard`), except status, transfer, duplicate, deleting the campaign and leaving it. Joining by invite → 409 too |
| GET | `/campaigns/{id}/members` | Member only |
| PATCH | `/campaigns/{id}/members/{username}` | OWNER; `{role: DM\|PLAYER}`; the owner's role is fixed |
| DELETE | `/campaigns/{id}/members/{username}` | Remove a member, or your own username to leave → **204**. Their characters stay, unclaimed; reservations and waiting claims are dropped. Their open live connections are closed, so they stop hearing the table at once. |
| POST | `/invitations` | Everyone, no sign-in; `{inviteCode}` → the campaign's name and who invites; 404 for a wrong or expired code |
| GET | `/campaigns/{id}/invites` | OWNER/DM; active (unexpired) invites |
| POST | `/campaigns/{id}/invites` | OWNER/DM; optional `{role, expiresInDays(1–30)}`, defaults PLAYER / 7 days; DM invites owner only |
| DELETE | `/campaigns/{id}/invites/{inviteId}` | OWNER/DM (DM invites: owner only) → **204** |
| POST | `/campaigns/join` | `{inviteCode}` (case-insensitive); wrong or expired → the same **404** |
| GET | `/campaigns/{id}/characters` | Includes `creatureSize` (TINY / SMALL / MEDIUM / LARGE / HUGE / GARGANTUAN), `claimStatus` (UNCLAIMED / PENDING / CLAIMED), who plays it, who it is reserved for, who asked for it, and for the caller `editable`, `claimable`, `canRelease`, `canDelete`. `summary` is the line its sheet's template makes |
| POST | `/campaigns/{id}/characters` | → **201**. OWNER/DM: unclaimed, or for `ownerUsername`. Player: for themselves; over the limit → 409, turned off → 403. `creatureSize` defaults to MEDIUM |
| GET | `/campaigns/{id}/characters/{cid}` | |
| PUT | `/campaigns/{id}/characters/{cid}` | The player who claimed it, or OWNER/DM. Left out, `creatureSize` stays as it is; tokens already on a map keep their size |
| GET | `/campaigns/{id}/characters/party` | The characters the caller may change: all for OWNER/DM, their own for a player. `[{characterId, characterName, campaignId, template {id, name, version}, summary, defense {label, value}, hp {field, current, max, buffer}, conditions {field, name, rounds, rows}, rests [{key, label}]}]`; null for a role the template doesn't have |
| GET | `/campaigns/{id}/characters/{cid}/sheet` | `{characterId, characterName, campaignId, campaignName, summary, template {id, name, version, definition}, values, computed, editable, partial}`. `partial`: another player's character, with only its public fields |
| PATCH | `/campaigns/{id}/characters/{cid}/sheet` | The player who claimed it, or OWNER/DM. `{templateId, templateVersion, values, shown}`: only the changed fields; null empties one. `shown` (optional) is what they held when read: one that someone else changed since → 409 naming it. Doesn't fit the template → 400 and nothing is saved; the template has changed → 409 |
| POST | `/campaigns/{id}/characters/{cid}/sheet/play` | The same people, with or without a live session. `{templateId, templateVersion, field, action, amount, value, shown, column, row}` → the sheet. `action`: `CHANGE` (add `amount`, stops at the ends), `SET` (`value`, if it still is `shown`), `ADD_ROW`, `REMOVE_ROW` (`row` as shown). Nothing left to take, or changed meanwhile → 409; not for play in the template → 400 |
| GET | `/campaigns/{id}/characters/{cid}/sheet/rests/{key}` | The same people. `{key, label, changes: [{field, column, row, label, from, to}]}`: what that rest of the template would give back now |
| POST | `/campaigns/{id}/characters/{cid}/sheet/rests/{key}` | The same people. `{templateId, templateVersion, shown, skip}`: takes the rest; `shown` is the list from the GET (another one by now → 409), `skip` the places in it to leave out. Answers with the sheet |
| POST | `/campaigns/{id}/characters/{cid}/sheet/rolls` | The same people; needs a running live session (else 409), except rolls the template allows at any time (hit dice). `{templateId, templateVersion, field, column, row, die, mode: EVERYONE\|GM\|SELF, edge: NONE\|ADVANTAGE\|DISADVANTAGE, critical}` → **201** `{message, label, roll, critical, sheet}`; `message` is null without a live session, `sheet` is there when the roll changed it. The dice come from the saved sheet; `column` and `row` (the row as shown) are for lists. The template or the row has changed → 409; nothing to roll → 400 |
| PUT | `/campaigns/{id}/characters/{cid}/sheet/template` | The same people. `{templateId}`: another template; answers with the new sheet. The old one's values are put away and come back with it |
| GET | `/campaigns/{id}/sheet-templates` | Any member. `[{id, name}]`, Basic (the default) first. `POST …/characters` takes one as `sheetTemplateId` |
| DELETE | `/campaigns/{id}/characters/{cid}` | OWNER/DM, or the player who both made and plays it → **204** |
| PUT | `/campaigns/{id}/characters/{cid}/image` | The player who claimed it, or OWNER/DM. Multipart `file`: PNG, JPEG or WebP, at most 2 MB and 1024 × 1024, else 400. Answers with the character; its `imageId` is new each time, null without a picture. Its tokens are sent again (TOKEN_UPDATED) |
| DELETE | `/campaigns/{id}/characters/{cid}/image` | The same people; takes it away and answers with the character |
| GET | `/campaigns/{id}/characters/{cid}/image/{imageId}` | Members. The picture, `nosniff`, cached privately for 7 days; one it no longer has → 404. Fetch it with the token as a blob |
| POST | `/campaigns/{id}/characters/{cid}/claim` | Player. **200**: it is theirs; **202**: waits for the GM. Taken, reserved for someone else, already asked for, over the limit or locked → 409 |
| POST | `/campaigns/{id}/characters/{cid}/release` | The player who claimed it (locked → 409) or OWNER/DM. Also withdraws the caller's own waiting claim |
| PUT | `/campaigns/{id}/characters/{cid}/owner` | OWNER/DM; `{username}`, or null for nobody. Ignores the limit |
| PUT | `/campaigns/{id}/characters/{cid}/reservation` | OWNER/DM; `{username}`, or null for anyone. Claimed → 409 |
| POST | `/campaigns/{id}/characters/{cid}/claim/approve`, `.../claim/decline` | OWNER/DM; nobody waiting → 409 |
| GET / PUT | `/campaigns/{id}/characters/settings` | Member reads, OWNER/DM changes: `{maxPerPlayer (1–20), claimsLocked, claimsNeedApproval, playersCreate}` |
| GET | `/campaigns/{id}/sessions` | Newest first. Players get PUBLIC only, with `gmNotes` null. `playedLive`: it has a chat log |
| POST | `/campaigns/{id}/sessions` | OWNER/DM → **201**; `{title, sessionNumber?, playedOn?, summary?, gmNotes?, visibility?}`. No number = next one; a taken number → 409 |
| GET | `/campaigns/{id}/sessions/{sid}` | A GM_ONLY session → 404 for players |
| PUT | `/campaigns/{id}/sessions/{sid}` | OWNER/DM; a null number or visibility keeps the current value. `baseSummary` and `baseGmNotes` (optional) are the texts the form opened with: lines added since by `/pubnote` and `/dmnote` are kept after the edited text |
| GET | `/campaigns/{id}/sessions/{sid}/messages` | Member. `{liveSessions: [{id, startedByName, startedAt, endedAt}], messages, hasMore}`: the chat, rolls and notes played under the entry that **this user may read**, the newest 100 or, with `?before={messageId}`, the 100 before it, oldest first. A GM_ONLY session → 404 for players |
| GET | `/campaigns/{id}/sessions/{sid}/recap` | OWNER/DM. `{draft, noteCount, currentSummary}`: a summary drafted from the entry's `/pubnote` lines. Saves nothing |
| DELETE | `/campaigns/{id}/sessions/{sid}` | OWNER/DM → **204** |
| GET | `/campaigns/{id}/npcs` | Alphabetical. Players get PUBLIC only, with `gmNotes` null |
| POST | `/campaigns/{id}/npcs` | OWNER/DM → **201**; `{name, title?, status?, creatureSize?, description?, gmNotes?, visibility?}` (defaults ALIVE / MEDIUM / PUBLIC) |
| GET | `/campaigns/{id}/npcs/{nid}` | A GM_ONLY NPC → 404 for players |
| PUT | `/campaigns/{id}/npcs/{nid}` | OWNER/DM; a null status, creatureSize or visibility keeps the current value |
| DELETE | `/campaigns/{id}/npcs/{nid}` | OWNER/DM → **204** |
| PUT, DELETE | `/campaigns/{id}/npcs/{nid}/image` | OWNER/DM; as for a character, answers with the NPC |
| GET | `/campaigns/{id}/npcs/{nid}/image/{imageId}` | As for a character; a GM_ONLY NPC → 404 for players |
| GET | `/campaigns/{id}/locations` | Alphabetical flat list with `parentId` (the client builds the tree) and visible `npcs` per location |
| POST | `/campaigns/{id}/locations` | OWNER/DM → **201**; `{name, parentId?, type?, description?, gmNotes?, visibility?}` (defaults OTHER / PUBLIC). Parent must be in the same campaign → else 400 |
| GET | `/campaigns/{id}/locations/{lid}` | A GM_ONLY location → 404 for players |
| PUT | `/campaigns/{id}/locations/{lid}` | OWNER/DM; `parentId` always applied (null = top level); moving inside itself or a descendant → 400 |
| DELETE | `/campaigns/{id}/locations/{lid}` | OWNER/DM → **204**; children move up a level, NPCs there lose their location |
| GET | `/campaigns/{id}/quests` | Active first, then completed, then failed. Players get PUBLIC only, with `gmNotes` null |
| POST | `/campaigns/{id}/quests` | OWNER/DM → **201**; `{title, status?, reward?, giverNpcId?, locationId?, description?, gmNotes?, visibility?}` (defaults ACTIVE / PUBLIC). Giver/location must be in the same campaign → else 400 |
| GET | `/campaigns/{id}/quests/{qid}` | A GM_ONLY quest → 404 for players |
| PUT | `/campaigns/{id}/quests/{qid}` | OWNER/DM; null status/visibility keeps the value; `giverNpcId`/`locationId` always applied (null clears) |
| DELETE | `/campaigns/{id}/quests/{qid}` | OWNER/DM → **204** |
| GET | `/campaigns/{id}/handouts` | OWNER/DM: all, newest first. Players: those they were shown, the latest first. `{id, campaignId, title, body, imageId, everyone, shownAt, shownTo, createdAt}`; `shownTo` (`[{username, displayName}]`) and `createdAt` are null for players |
| POST | `/campaigns/{id}/handouts` | OWNER/DM → **201**; multipart `title` (≤100), `body?` (≤10,000), `file?` (PNG, JPEG or WebP, at most 15 MB and 4096 × 4096). Neither text nor picture → 400. No player has it yet |
| GET | `/campaigns/{id}/handouts/{hid}` | One a player wasn't shown → 404 |
| GET | `/campaigns/{id}/handouts/{hid}/image/{imageId}` | Its picture, cached privately for 7 days; who may read the handout, else 404 |
| PUT | `/campaigns/{id}/handouts/{hid}` | OWNER/DM; multipart as for POST. `file` replaces the picture, `removeImage=true` takes it away, neither keeps it |
| PUT | `/campaigns/{id}/handouts/{hid}/readers` | OWNER/DM; `{everyone, usernames?}`: who has it from now on; not everyone and no names takes it back. Someone who isn't a player here → 400. Opens it (HANDOUT_SHOWN) for those who are new |
| POST | `/campaigns/{id}/handouts/{hid}/show-again` | OWNER/DM → **204**; HANDOUT_SHOWN to all players who have it; nobody → 409 |
| DELETE | `/campaigns/{id}/handouts/{hid}` | OWNER/DM → **204** |
| GET | `/campaigns/{id}/maps` | OWNER/DM: every map, by name. Players get `[]` (they see only the map shown live) |
| POST | `/campaigns/{id}/maps` | OWNER/DM → **201**; multipart `file` (PNG, JPEG or WebP by its bytes; ≤15 MB → else **413**; ≤8192 × 8192), optional `name` (default: the file name) and `locationId` (same campaign, else 400) |
| GET | `/campaigns/{id}/maps/{mid}` | OWNER/DM; players only while it is the shown map of the running live session, else 404 |
| GET | `/campaigns/{id}/maps/{mid}/image` | As above. The picture, `nosniff`, cached privately for 7 days. Always the whole picture, also under fog of war: the player's page covers the hidden parts. Fetch it with the token as a blob |
| PUT | `/campaigns/{id}/maps/{mid}` | OWNER/DM; `{name, locationId}` (null clears the location) |
| DELETE | `/campaigns/{id}/maps/{mid}` | OWNER/DM → **204**; if it is the shown map, it is taken down for everyone first (MAP_CHANGED); the file is deleted after the commit |
| GET | `/campaigns/{id}/safety` | Member. The lines and veils `[{id, kind: LINE\|VEIL, text}]`, the same for everyone: lines first, then by the alphabet |
| POST | `/campaigns/{id}/safety` | Any member → **201**; `{kind, text}` (≤200). Already there, or 100 of them → 409. Who added it isn't stored |
| PUT | `/campaigns/{id}/safety/{sid}` | OWNER/DM; `{kind, text}` |
| DELETE | `/campaigns/{id}/safety/{sid}` | OWNER/DM → **204** |
| GET | `/campaigns/{id}/schedule` | Member. `{sessions: [{id, title, startsAt, durationMinutes, place, notes, answers}], polls: [{id, title, durationMinutes, place, notes, options: [{id, startsAt, answers}]}]}`: sessions that aren't over, soonest first. `answers` has every member: `[{username, displayName, answer: YES\|MAYBE\|NO\|null}]`. Times are UTC instants |
| POST | `/campaigns/{id}/schedule/sessions` | OWNER/DM → **201**; `{title, startsAt, durationMinutes, place?, notes?}`. Not in the future or over two years ahead → 400; 20 planned → 409 |
| PUT | `/campaigns/{id}/schedule/sessions/{sid}` | OWNER/DM; as for POST. Another `startsAt` clears all answers |
| DELETE | `/campaigns/{id}/schedule/sessions/{sid}` | OWNER/DM → **204** |
| PUT | `/campaigns/{id}/schedule/sessions/{sid}/answer` | Any member, for themself; `{answer, startsAt}`, null takes it back. `startsAt` isn't the session's any more → 409 |
| GET | `/campaigns/{id}/schedule/sessions/{sid}/calendar` | Member. The session as `text/calendar` |
| POST | `/campaigns/{id}/schedule/polls` | OWNER/DM → **201**; `{title, dates, durationMinutes, place?, notes?}`, 2 to 20 dates. 5 open polls → 409 |
| PUT | `/campaigns/{id}/schedule/polls/{pid}` | OWNER/DM; as for POST. Dates that stay keep their votes |
| DELETE | `/campaigns/{id}/schedule/polls/{pid}` | OWNER/DM → **204** |
| PUT | `/campaigns/{id}/schedule/polls/{pid}/options/{oid}/vote` | Any member, for themself; `{answer}`, null takes it back. A date that has passed → 409 |
| POST | `/campaigns/{id}/schedule/polls/{pid}/options/{oid}/pick` | OWNER/DM → **201**, the planned session, with the votes for that date as answers. The poll is deleted |
| GET | `/campaigns/{id}/loot` | Member. `{currencies: [{id, name}], stash: {money, items}, characters: [{id, name, playedBy, mine, editable, money, items}], treasures: [{id, name, money, items}], log: [{text, at}]}`; money: `[{currencyId, amount}]`, items: `[{id, name, quantity, notes, gmNotes}]`. For players `treasures` is always empty and `gmNotes` null. Log: the newest 100, newest first. **Every request below answers with this, 200** |
| POST | `/campaigns/{id}/loot/items` | `{holder, name, quantity, notes?, gmNotes?}`. A holder is `{characterId}`, `{treasureId}` (GMs) or `{}` for the stash. Joins the same item (name and notes) there. 500 different items → 409 |
| PUT | `/campaigns/{id}/loot/items/{iid}` | `{name, notes?, gmNotes?}` |
| POST | `/campaigns/{id}/loot/items/{iid}/change` | `{holder, change}`, positive or negative; none left removes it. Too few, or not with that holder any more → 409 |
| POST | `/campaigns/{id}/loot/items/{iid}/move` | `{from, to, quantity}`. As above; a player to a character nobody plays → 403 |
| POST | `/campaigns/{id}/loot/money/change` | `{holder, currencyId, change}`. Not enough → 409 |
| POST | `/campaigns/{id}/loot/money/move` | `{from, to, currencyId, amount}`. Not enough → 409 |
| POST | `/campaigns/{id}/loot/split` | `{money: [{currencyId, amount}], between: [{characterId}]}`, from the stash. Not enough → 409; nobody would get anything → 400 |
| POST, PUT, DELETE | `/campaigns/{id}/loot/currencies[/{cid}]` | OWNER/DM; `{name}`. At most 10; deleting one that somebody has → 409 |
| POST, PUT, DELETE | `/campaigns/{id}/loot/treasures[/{tid}]` | OWNER/DM; `{name}`. At most 50; deleting one deletes what is in it |
| POST | `/campaigns/{id}/loot/treasures/{tid}/give-out` | OWNER/DM. All of it goes to the stash and the treasure is gone. Empty → 409 |
| GET | `/campaigns/{id}/advancement` | Member. `{mode: XP|MILESTONES, gm, characters: [{id, name, playedBy, mine, level, xp, nextLevelAt}], awards: [{id, kind: XP|LEVEL, reason, by, at, shares: [{characterId, name, amount}]}]}`. `nextLevelAt` only for 5th Edition sheets; `characterId` null once deleted. Awards: the newest 200. **Every request below answers with this, 200** |
| PUT | `/campaigns/{id}/advancement/mode` | OWNER/DM; `{mode}` |
| POST | `/campaigns/{id}/advancement/awards` | OWNER/DM; `{kind, amount, split, reason?, characters: [{characterId}]}`. XP only in XP mode, and only XP splits (what doesn't divide is dropped) → else 400; at most 10 levels at once; over level 30 → 409, and nobody gets it |
| GET | `/campaigns/{id}/journal` | Member. My entries and everyone's shared ones, newest first: `[{id, title, body, shared, author, mine, session: {id, number, title}?, createdAt, updatedAt}]`; `session` null when the reader may not see it |
| POST | `/campaigns/{id}/journal` | Member; `{title, body?, shared, sessionId?}` → **201**. A session the writer can't see → 404; 1,000 entries per member and campaign → 409 |
| PUT | `/campaigns/{id}/journal/{eid}` | Author only (others: 404); as POST |
| DELETE | `/campaigns/{id}/journal/{eid}` | Author only (others: 404) → **204** |
| DELETE | `/campaigns/{id}/advancement/awards/{aid}` | OWNER/DM. Takes it back from the characters still there and forgets it. Would go below level 1 or 0 XP → 409 |
| POST | `/campaigns/{id}/live/x-card` | Any member → **204**, always the same; no session running → 409. Sends X_CARD to the GMs. No rate limit on purpose |
| DELETE | `/campaigns/{id}/live/x-card/{tapId}` | OWNER/DM → **204**: seen, not shown again on the next load. A newer tap stays |
| GET | `/campaigns/{id}/live` | Member. `{session, messages, xCardTap}` (`xCardTap`: the last X-card tap no GM has closed; always null for players): the running live session (or null) and the latest 200 messages **this user may read**, oldest first |
| POST | `/campaigns/{id}/live` | OWNER/DM → **201**; `{gameSessionId?, title?}`. Continues that session log entry, or creates the next numbered one. Already running → 409; a GM-only entry → 400 |
| POST | `/campaigns/{id}/live/end` | OWNER/DM → **204** |
| POST | `/campaigns/{id}/live/messages` | Member → **201**; `{text, speakAs?}` (≤2000). `speakAs` is `{kind: USER\|CHARACTER\|NPC, id}`: your own character, or (OWNER/DM) an NPC; else 403. Not running → 409. See the command table below |
| PUT | `/campaigns/{id}/maps/{mid}/grid` | OWNER/DM; `{cell (8..2048), offsetX, offsetY, visible, snap, distance, unit, diagonals: EQUAL\|ALTERNATE\|EXACT}`, sizes in pixels of the picture. Returns the map (its `grid` is null without one; the live `activeMap` has it too). Sends MAP_CHANGED when the map is shown. Snapping happens in the page; the server takes any place |
| DELETE | `/campaigns/{id}/maps/{mid}/grid` | OWNER/DM; takes the grid away and returns the map |
| PUT | `/campaigns/{id}/maps/{mid}/fog` | OWNER/DM; `{enabled}` turns the fog of war on (all hidden the first time) or off (what was revealed is kept). Returns the fog, as the map and the live `activeMap` carry it: `{enabled, cols, rows, revealed, version}`; `revealed` is a Base64 bitmap, null while off. Sends FOG_CHANGED to the table, or only to GMs while the map isn't shown, and TOKEN_ADDED / TOKEN_REMOVED to players for tokens that come out of the fog or are now in it |
| POST | `/campaigns/{id}/maps/{mid}/fog/paint` | OWNER/DM; `{reveal, shape: RECTANGLE\|BRUSH, points: [{x, y}], radius?}`: two corners, or 1 to 500 points and a radius (a fraction of the width). 409 while the fog is off. Returns and sends the same |
| POST | `/campaigns/{id}/maps/{mid}/fog/fill` | OWNER/DM; `{reveal}`: the whole map. The same otherwise |
| GET | `/campaigns/{id}/maps/{mid}/drawings` | `{drawings: [{id, username, name, color, size, marker, gmOnly, lines, fill, text?, x?, y?, version}], playersDraw, canUndo, canRedo}`. Players: only the shown map (404 otherwise), without GM-only ones, a GM's drawings cut to what is in the light |
| POST | `/campaigns/{id}/maps/{mid}/drawings` | Draw: `{color, size, marker?, gmOnly?, lines, fill}` or `{color, size, text, x, y}`; places and sizes are fractions of the map. 403 for players while a GM stopped them. This and the next five return `{drawings, removed: [{id, version}], canUndo, canRedo}` and send DRAWINGS_CHANGED |
| POST | `/campaigns/{id}/maps/{mid}/drawings/erase` | `{points: [x, y, ...], radius, onlyMine?}` cuts away what is under it (players: of their own) |
| POST | `/campaigns/{id}/maps/{mid}/drawings/clear` | `{username}`: all of theirs, null for everyone's. Players: only their own (403) |
| POST | `/campaigns/{id}/maps/{mid}/drawings/undo`, `/redo` | My own last action on this map |
| POST | `/campaigns/{id}/maps/{mid}/drawings/show` | OWNER/DM; players see the GM-only drawings from now on |
| PUT | `/campaigns/{id}/players-draw` | OWNER/DM; `{allowed}`: whether players may draw. 204 |
| GET | `/campaigns/{id}/maps/{mid}/tokens` | OWNER/DM: all. Players: only for the shown map of the running session (else 404), without hidden tokens and without those in the fog of war, except their own character's; HP only on their own character. A character's token shows the hit points and conditions of its sheet if the template has those roles. Each has `creatureSize`, `size` (5 ft squares along a side, 0.5 to 6; the page scales it to the grid's `distance` and `unit`) and, for the GM only, `normalSize` (the character's or NPC's own size, or the one an enemy was added with) |
| POST | `/campaigns/{id}/maps/{mid}/tokens` | OWNER/DM → **201**; `{kind, characterId \| npcId \| name, count (enemies, 1–50, laid out in a block around x, y; more than one makes a group named `name`, with the next free colour), hpDice (enemies: max HP rolled for each), playerName (enemies: what players see, numbered like the name), x, y, maxHp, hp, hidden, creatureSize (enemies; default MEDIUM)}`. Characters and NPCs bring their own size. Numbers P1, N1, E1… per map; a character or NPC already on the map → 409 |
| PUT | `/campaigns/{id}/maps/{mid}/tokens/positions` | `{moves: [{id, x, y, version}]}` (≤100). GM: any unlocked token; player: own unhidden character token on the shown map; any token they can't see → 404. Locked → 409 |
| PATCH | `/campaigns/{id}/maps/{mid}/tokens/{tid}` | GM: `{name (enemies), hidden, locked, creatureSize, size, rotation, hp, maxHp, clearHp, conditions, initiative (-1000..1000), clearInitiative}`; a player: `conditions` on their own token only. HP or conditions that the character's sheet keeps → 400: change them with `…/sheet/play`. `size` left out is the usual one for the name; GARGANTUAN takes 4, 5 or 6; a number that doesn't fit the name → 400 |
| DELETE | `/campaigns/{id}/maps/{mid}/tokens/{tid}` | OWNER/DM → **204** |
| DELETE | `/campaigns/{id}/maps/{mid}/tokens` | OWNER/DM → **204**; clears the map and restarts numbering |
| POST | `/campaigns/{id}/maps/{mid}/token-groups` | OWNER/DM → **201**; `{tokenIds (1–200 enemies), name?}` puts them in a new group (they leave theirs; groups left empty go); without a name, named after them. Returns the tokens. Tokens carry `groupId` and `groupName` for the GM only |
| PATCH | `/campaigns/{id}/maps/{mid}/token-groups/{gid}` | OWNER/DM; `{name?, hidden?, locked?, color?, playerName?}`: renames the group, hides or locks every token in it, sets its colour ("" none) or the name players see ("Shadow" → Shadow 3; "" the GM's); players gain or lose the tokens live |
| DELETE | `/campaigns/{id}/maps/{mid}/token-groups/{gid}` | OWNER/DM; ungroups, the tokens stay |
| POST | `/campaigns/{id}/maps/{mid}/tokens/bulk` | OWNER/DM; `{tokenIds (1–200), damage? \| heal?, halfIds?, addConditions?, removeConditions?}`: damage (half to `halfIds`, not below 0) or healing (from 0, up to max) and conditions for many; tokens whose HP or conditions are on a sheet, or without HP, are left out of that part. Returns those that changed |
| POST | `/campaigns/{id}/maps/{mid}/tokens/restore` | OWNER/DM → **201**; puts a removed token back with its number, into its group (`groupId`) if that is still there (undo), and with an enemy's picture (`imageId`) if it still exists, which is a day after the last enemy with it went; a number in use or never given out → 409 |
| PUT | `/campaigns/{id}/maps/{mid}/tokens/image` | OWNER/DM. Multipart `file` (PNG, JPEG or WebP, at most 2 MB and 1024 × 1024) and `tokenIds` (1 to 100, enemies only, else 400): they get this one picture together. Answers with the tokens and sends TOKEN_UPDATED to who may see them |
| DELETE | `/campaigns/{id}/maps/{mid}/tokens/image?tokenIds=` | OWNER/DM; takes theirs away |
| GET | `/campaigns/{id}/maps/{mid}/tokens/{tid}/image/{imageId}` | A token's picture, also a character's or NPC's (the token's `imageId`). Who may see the token; for a player, one that is hidden, in the fog or on a map that isn't shown → the same 404 as a missing one |
| GET | `/campaigns/{id}/maps/{mid}/combat` | `{mapId, round (0 = none), turnTokenId}`. Players: only the shown map (else 404); `turnTokenId` is null while a token that this player can't see (hidden, or in the fog) acts |
| POST | `/campaigns/{id}/maps/{mid}/combat/roll` | `{tokenIds, dice}`: rolls for each token; without `dice` a character's token rolls what its sheet says and the others 1d20. A player: own character, once (then 409). 409 when the campaign has initiative off |
| POST | `/campaigns/{id}/maps/{mid}/combat/start`, `/previous` | OWNER/DM. Start needs at least one score (else 409) |
| POST | `/campaigns/{id}/maps/{mid}/combat/next` | `{turnTokenId}` ends that turn; GM or the acting character's player (else 403); 409 if the turn has already moved on. Conditions written "Poisoned (3)" lose a round when their token's turn ends, on the sheet if that keeps them |
| DELETE | `/campaigns/{id}/maps/{mid}/combat` | OWNER/DM → **204**; ends combat and clears every score |
| POST | `/campaigns/{id}/live/measure` | Members → **204**; `{mapId, shape: RULER\|CONE\|CIRCLE\|LINE\|CUBE, x, y, toX, toY}`. Same audience, rules and rate limit as a ping (a GM's that starts or ends in the fog goes only to GMs); sends MEASURE. Not stored. The page starts a shape exactly where the pointer went down and never snaps it; Shift rounds its length to whole squares |
| POST | `/campaigns/{id}/live/ping` | Members → **204**; `{mapId, x, y}` (fractions 0..1). The shown map pings the table (PING); a GM's other map pings GMs only, and so does a GM's ping in the fog of war (`gmOnly`); a player on any other map → 404. 5 per 3 s per user, then **429**. Not stored |
| POST | `/campaigns/{id}/live/view` | OWNER/DM → **204**; `{mapId, x, y, zoom}` ("look here"; zoom 0.25–32 × fit). Only for the shown map (else 409). Sends VIEW to the table. 2 per second. Not stored |
| PUT | `/campaigns/{id}/live/map` | OWNER/DM; `{mapId}` shows that map to the table, `null` puts it away. Sends MAP_CHANGED and a chat line (not when nothing changes). Not running → 409; a map from elsewhere → 400. The session (in GET `/live` and every session event) carries `activeMap: {id, name, width, height}` |
| GET | `/campaigns/{id}/live/speakers` | Member. Who I may speak as: myself, my characters here, and (OWNER/DM) every NPC |

### Live session commands and who reads them

| Typed | Stored as | Who can read it | Side effect |
|---|---|---|---|
| plain text | CHAT | everyone | |
| `/me draws a sword` (`/emote`) | EMOTE | everyone | |
| `/roll 1d20+5 1d20+5 Attack` (`/r`) | ROLL | everyone | rolled on the server; several rolls and `3x1d20+5` repeats, at most 10 |
| `/gmroll …` (`/gr`) | ROLL, audience GM | OWNER, DMs and the roller | |
| `/selfroll …` (`/sr`) | ROLL, audience AUTHOR | **the roller only** | |
| `/w Pip …`, `/w "Two Words" …` (`/whisper`) | CHAT, audience WHISPER | **the sender and the recipient only**: not the DM | name = username, display name or its first word, or a character they play; unclear → 400 |
| `/w gm …` | CHAT, audience GM | OWNER, DMs and the sender | |
| `/note …` | PRIVATE_NOTE | **the author only**: not even the DM | |
| `/pubnote …` | PUBLIC_NOTE | everyone | appended to the entry's summary as "Name: text", with the results of inline rolls |
| `/dmnote …` | DM_NOTE (OWNER/DM only, else 403) | OWNER and DMs | appended to the entry's GM notes, with the results of inline rolls |

Every message above may hold inline rolls, `[[1d20+5]]`, rolled on the server: chat, emotes, whispers, notes and
the label of a roll command (its rolls come last in `rollDetail`). The session log is plain text, so it gets
`17 (1d20+5)` in their place.

Dice: `NdS` terms joined by `+`/`-`, plus numbers; `d%` = d100; `khK`/`klK` keep the highest/lowest K
(`2d20kh1` advantage, `4d6kh3`). At most 100 dice per term, 200 in all, 1000 sides, 20 terms, 10 rolls
per command or message. Text after the rolls is the label (it may start with a number, since every roll
must contain dice); with no roll it rolls 1d20. Bad dice → 400 with an example. Every die is stored in
`rollDetail` (`{rolls: [{expression, total, breakdown, terms: [{type, sign, count, sides, keep, value,
dice: [{value, kept}]}]}]}`) for drawing; `rollTotal` is set only when there is exactly one roll.

**WebSocket.** STOMP over a plain WebSocket at `ws://<host>:8080/ws` (`VITE_WS_URL` overrides the
client's default). The CONNECT frame carries `Authorization: Bearer <jwt>`. Clients only listen:
`/topic/campaigns/{id}/live` (`{id}` is the public id; everyone; subscribing needs membership) and `/user/queue/live` (GM-only
and private messages, sent only to the users allowed to read them). `/user/queue/notifications` only says that the
user's notifications changed. Clients can't SEND; posting goes
through REST. Events `{type: STARTED|ENDED|MESSAGE|MAP_CHANGED|TOKEN_ADDED|TOKEN_MOVED|TOKEN_UPDATED|TOKEN_REMOVED|COMBAT_CHANGED|FOG_CHANGED|DRAWINGS_CHANGED|HANDOUTS_CHANGED|HANDOUT_SHOWN|SAFETY_CHANGED|SCHEDULE_CHANGED|LOOT_CHANGED|JOURNAL_CHANGED|X_CARD|PING|VIEW|MEASURE, campaignId, session?, message?, mapId?, tokens?, removedTokenIds?, combat?, fog?, handoutId?, tapId?, signal?}` (`signal`: `{mapId, x, y, zoom?, username, name, shape?, toX?, toY?, gmOnly?}`` go out after the
transaction commits. The in-memory broker suits one server; several servers would need a relay
(for example RabbitMQ).

## 4. Data model (Flyway `db/migration`)

| Migration | Table | Key columns |
|---|---|---|
| V49 | `app_user` | + first_steps_hidden (false; true for accounts from before it): the dashboard's checklist is finished or skipped |
| V50 | `campaign` | + sample (false): the ready-made one to look around in; first steps leave it out |
| V51 | `map_drawing` | public_id, map_id, author_id (null when the account is gone), by_gm, gm_only, color, size, marker, state (JSON: lines and fill, or text; null once erased), version, created_at |
| V51 | `map_drawing_action`, `map_drawing_step` | What someone did on a map and each drawing's state before and after, for undo and redo |
| V51 | `campaign` | + players_draw (true) |
| V1, V2 | `app_user` | username ⚷, email ⚷, password_hash (BCrypt), display_name, enabled |
| V3 | `campaign` | name, description, system, owner_id → app_user (RESTRICT) |
| V4 | `campaign_member` | PK (campaign_id, user_id), role, joined_at; cascades on delete |
| V5 | `player_character` | campaign_id, owner_id (null = unclaimed, since V17), name, race, class_name, level, description |
| V6 | `campaign_invite` | invite_code ⚷, role, expires_at; cascades with the campaign |
| V7 | `game_session` | session_number (unique per campaign), title, played_on, summary, gm_notes, visibility, created_by (SET NULL); cascades with the campaign |
| V8 | `npc` | name, title, status, description, gm_notes, visibility, created_by (SET NULL); cascades with the campaign |
| V9 | `location` (+ `npc.location_id`) | parent_id (self-reference), name, type, description, gm_notes, visibility, created_by; `npc.location_id` is SET NULL when its location is deleted |
| V10 | `quest` | title, status, reward, description, gm_notes, visibility, giver_npc_id and location_id (both SET NULL), created_by; cascades with the campaign |
| V11 | `live_session`, `live_message` | live_session: campaign_id, game_session_id (both CASCADE), started_by (SET NULL), started_at, ended_at; at most one running per campaign (partial unique index). live_message: kind, audience (TABLE / GM / AUTHOR), text, roll_expression / roll_total / roll_breakdown, author_id (SET NULL) |
| V12 | `live_message` changes | `roll_detail` (JSON text), `recipient_id` (SET NULL), `speaker_name`, `speaker_kind`; `roll_expression` up to 500; kind gains EMOTE, audience gains WHISPER |
| V13 | `campaign_map` | name, storage_key (unique), content_type, size_bytes, width, height, location_id (SET NULL), created_by (SET NULL); cascades with the campaign (its files are deleted after the commit) |
| V14 | `live_session.active_map_id` | The map shown to the table; SET NULL when the map is deleted |
| V22 | `sheet_template`, `player_character` | sheet_template: template_key ⚷ (`basic`), name, version, definition (JSONB; the format is in FEATURE_MAP.md, 5.1). player_character + sheet_template_id (every existing one: Basic) and sheet_values (JSONB). Race, class, level and description stay in their columns; a sheet's "profile" fields show those |
| V23 | `sheet_template`, `player_character` | The `fifth-edition` template. player_character + other_sheet_values (JSONB): the values of templates the character used before, by template_key |
| V24 | `sheet_template` | Version 2 of `fifth-edition`: what can be rolled, and its rules for advantage and critical hits. No values change |
| V25 | `sheet_template` | Version 3 of `fifth-edition`: what is counted during play, short and long rests, what death saves and hit dice do, and the field `half_hit_dice`. No values change |
| V26 | `sheet_template`, `player_character` | Version 4 of `fifth-edition`: the role `conditions`. Hit points and conditions that only a character's token had were copied to its 5th Edition sheet; map_token's own hp, max_hp and conditions stay, unused while the sheet has those roles |
| V27 | `campaign_map` | + fog_enabled (false), fog_revealed (bitmap of the revealed cells, 512 along the longer side; NULL = nothing), fog_version |
| V28 | `token_image`, `player_character`, `npc`, `map_token` | Pictures of tokens: public_id, campaign, storage_key, content_type, size_bytes, released_at (when the last enemy with it went; deleted a day later). + image_id on the other three (SET NULL; map_token's for enemies only) |
| V29 | `handout`, `handout_reader` | handout: public_id, campaign_id, title, body, image_id ⚷ (public, new with every picture), image_key, image_type, image_bytes, shown_to_all_at (set while everyone has it), created_at. handout_reader: a chosen player, shown_at; cascades with the handout and with the campaign membership |
| V30 | `safety_topic`, `live_session` | safety_topic: public_id, campaign_id, kind (LINE / VEIL), text; one of each kind and text. Deliberately no author and no time. + live_session.x_card_tap: a random id for the last tap of the X-card that no GM closed yet |
| V33 | `party_loot`, `loot_currency`, `loot_treasure`, `loot_item`, `loot_money`, `loot_log` | party_loot: one row per campaign, locked by every change. loot_currency and loot_treasure: public_id, campaign_id, name. loot_item (public_id, name, quantity, notes, gm_notes) and loot_money (currency_id, amount; one row per currency and holder): character_id or treasure_id, or neither for the stash. loot_log: finished text, created_at; the newest 100 per campaign |
| V34 | `advancement_award`, `advancement_share`; `campaign.advancement`, `player_character.xp` | advancement: XP or MILESTONES (the default). xp: never below 0. advancement_award: public_id, campaign_id, kind, reason, awarded_by (the name then), created_at. advancement_share: award_id, character_id (set null when deleted), character_name, amount |
| V35 | `journal_entry` | public_id, campaign_id, author_id (deleted with the account), session_id (set null when the session is deleted), title, body, shared, created_at, updated_at |
| V36 | `campaign.status`, `campaign.status_changed_at` | status: ACTIVE (the default), COMPLETED or ARCHIVED |
| V45 | `error_group`, `error_event` | What went wrong: each kind once (by hash; no person, no message text), and each time under its code. Kept 30 days |
| V44 | `email_code` | + new_email: the address the code would change to (NULL: it confirms the current one). Codes over a day old are deleted nightly |
| V43 | `refresh_token` | + device ("Firefox on Windows"), signed_in_at; a partial index on live sign-ins, which every request checks |
| V42 | `map_token_group`, `map_token` | + map_token_group.color (one of eight, or none); + map_token.player_name (enemies: the name players see) |
| V41 | `map_token_group`, `map_token` | Enemy groups: public_id, map_id (CASCADE), name, created_at. + map_token.group_id (SET NULL) |
| V32 | `notification`, `notification_preference`, `email_code`, `app_user`, `scheduled_session` | notification: public_id, campaign_id and user_id (cascades with the membership), kind, created_at, read_at, what it points at (all cascade; no text, except title and start of a cancelled session), email_due_at, emailed_at, email_attempts. notification_preference: only what differs from the default. email_code: hash, expiry, tries and how many were sent. + app_user.time_zone, email_confirmed_at; scheduled_session.remind_at (NULL = done) |
| V31 | `scheduled_session`, `scheduled_session_answer`, `schedule_poll`, `schedule_poll_option`, `schedule_poll_vote` | scheduled_session: public_id, campaign_id, title, starts_at and ends_at (TIMESTAMPTZ), place, notes, revision (for the calendar file). schedule_poll: the same with duration_minutes, and its dates in schedule_poll_option. Answers and votes: YES / MAYBE / NO, one per member; they cascade with the campaign membership |
| V21 | `player_character`, `npc`, `map_token` | + creature_size on each (MEDIUM); map_token.size is now DOUBLE PRECISION and must fit the name (Tiny 0.5, Gargantuan 4 to 6); map_token.normal_size (enemies only). Old tokens kept their squares: 1 Medium, 2 Large, 3 Huge, 4 to 6 Gargantuan |
| V20 | `campaign_map` | + grid_cell (NULL = no grid), grid_offset_x / y, grid_visible, grid_snap, grid_distance (5), grid_unit (ft), grid_diagonals (EQUAL) |
| V19 | `map_token`, `campaign_map`, `campaign` | + map_token.initiative; campaign_map.combat_round (0 = none), turn_token_id (SET NULL); campaign.initiative_enabled (true) |
| V17 | `player_character`, `campaign` | + created_by_id, claimed_at, reserved_for_id, claim_requested_by_id (all people SET NULL on delete); campaign + max_characters_per_player (1; higher where a player already had more), claims_locked, claims_need_approval, players_create_characters |
| V16 | `refresh_token` | user_id (CASCADE), token_hash (SHA-256, unique), family_id (one per sign-in), created_at, expires_at, revoked_at, replaced_by_id; expired rows are deleted nightly |
| V15 | `map_token` (+ `campaign_map.next_*_number`) | map_id, kind (PC / NPC / ENEMY), number (unique per map and kind), player_character_id or npc_id (CASCADE; each at most once per map), name (enemies), x / y (fractions 0..1), size 1..6, rotation, hidden, locked, hp, max_hp, conditions (newline-separated), version; cascades with the map |
| V18 | `public_id` on every table users can see | `campaign`, `campaign_invite`, `player_character`, `npc`, `location`, `quest`, `game_session`, `campaign_map`, `map_token`, `live_session`, `live_message`: CHAR(12), unique, random. Existing rows were filled in by the migration |

> ⚠️ **Migrations were renumbered on this branch.** The old `V3__seed_admin.sql` was removed and
> V4–V6 moved down by one. A database that applied the *old* numbering fails Flyway validation. Fix it
> by recreating the database (`docker compose down -v`, or drop and recreate the schema). Your current
> local database already matches the new numbering. **Don't renumber migrations once they have reached
> a shared or production database.**

---

## 5. Running locally

Quickest: `cd backend && ./mvnw spring-boot:test-run` runs the app on a built-in PostgreSQL 16
(`testdb` profile, `TestDatabaseConfig` in the test sources; data in `backend/.testdb/`,
user `testuser` / `testpassword`, IntelliJ run configuration in `backend/.run/`), so steps 1
to 3 aren't needed. H2 isn't possible: the migrations use PL/pgSQL, JSONB and partial indexes.

1. Postgres: `docker compose up -d` (db `mythkeeper`, user `mythkeeper`, password `password`),
   or use a local install.
2. Backend config: `application.properties` activates the `local` profile. Copy
   `application-example.properties` to `application-local.properties` (gitignored) and set the
   datasource credentials and a `jwt.secret` of at least 32 bytes. **The credentials must match
   your Postgres.** The compose file uses password `password`.
3. `cd backend && ./mvnw spring-boot:run` → http://localhost:8080/api/health
4. `cd frontend && npm install && npm run dev` → http://localhost:5173
   (set `VITE_API_URL` in `frontend/.env.local` to point the UI at another API). It also prints a link and QR code
   for phones on the same Wi-Fi: the dev server passes `/api` and `/ws` on to the backend (`frontend/vite.config.ts`).
   This is only in the dev server, never in a build.
5. Uploaded maps and token pictures go to `backend/uploads/` (gitignored; `app.storage.dir` changes it).
6. Tests: `./mvnw test`. They run on a fresh built-in PostgreSQL, never on your own database; CI
   uses its own Postgres service (`SPRING_PROFILES_ACTIVE=ci`).

---

## 6. Review findings (this pass)

### Fixed

**Frontend**
- **The build was broken** (about 30 TypeScript errors). `CampaignDashboard` held dead copy-pasted
  edit code. `CampaignResponse` was missing `role`, `ownerUsername` and `updatedAt`. `CharacterList`
  imported a missing function and used the wrong filename case. `JoinCampaignForm` used a non-type
  import of `FormEvent`.
- `AuthProvider` was mounted twice (in `main.tsx` and in `App.tsx`), and `/users/me` was fetched twice
  on login. Login now uses the `user` from the login response.
- No route for `/` (blank page) and no catch-all. Sidebar links led to blank pages. Unbuilt sections
  now show as disabled "Soon" items, and unknown paths show a Not Found page.
- `PublicRoute` existed but was not used, so signed-in users could still open `/login`.
- Edit and invite controls were shown only to OWNER, although the API also allows DM.
- No delete-campaign UI, and errors were swallowed: the join form always said "Invalid invite code".
  Server messages are now shown.
- The API base URL was hard-coded. It is now `VITE_API_URL`, with the old value as the default.
- Full-page reload on the dashboard's "View All" link (`<a>` → `<Link>`).
- Lint: React-hooks v7 errors (setState in effects), an empty interface, and fast-refresh exports.

**Backend**
- **Deleting a campaign returned 500.** The membership loaded for the permission check still
  referenced the campaign in the persistence context. The fix is a bulk delete, with the database's
  `ON DELETE CASCADE` removing the child rows.
- The catch-all exception handler turned malformed JSON, bad path IDs, unknown routes and
  "user not found" into **500**, and logged nothing. They now return 400/404/405/409 with messages,
  and unexpected errors are logged.
- Validation errors now name the failing fields instead of a bare "Invalid request".
- `GET /api/v1/users` listed every account to any logged-in user. It is removed (the UI never
  used it).
- Removed `System.out.println` from `/users/me`. The JWT filter no longer logs every request at INFO,
  or full stack traces for expired tokens.
- `/error`, `/api/health` and `/actuator/health` are now reachable without a token. Before, errors
  on public routes were masked as 401.
- N+1 queries in the campaign list, the member list and the character list.
- `open-in-view` is disabled, and transactions are explicit.
- CORS origins are configurable (`app.cors.allowed-origins`).
- `POST /auth/register` now returns 201.

### Open issues and risks (not fixed)

| # | Issue | Suggested action |
|---|---|---|
| 1 | ~~`application-prod.properties` tracked in git~~ ✅ Resolved: the file (always empty, so no secret was exposed) is removed and gitignored. Prod reads its config from environment variables (see README). | — |
| 4 | ~~The JWT expires after 1 h with no refresh~~ ✅ Refresh tokens (X.7). The 15-minute access token still lives in `localStorage`; the refresh token is an httpOnly cookie. | Sign-in throttling and the signed-in devices list (8.3) are done; an access token ends with its sign-in. |
| 5 | ~~No ownership transfer: the owner can't leave, only delete the campaign.~~ ✅ Fixed (7.6): the owner hands the campaign to another member and can then leave. | — |
| 6 | ~~Removed members' characters stay in the campaign but have no active owner.~~ ✅ Fixed: they are released, and the GM can assign them. | Done. |
| 7 | ~~The header always says "Dashboard"; dashboard counts hard-coded to 0~~ ✅ Resolved: per-route titles and `/users/me/summary`. | — |
| 8 | Usernames are case-sensitive, and there is no rate limiting on login. | Normalize usernames; throttle auth endpoints. |
| 9 | README previously advertised Swagger, TanStack Query, Material UI and Spring Boot 3, none of which are in the project. | README corrected. Swagger is now installed. |
| 10 | ~~Frontend tests: no test runner~~ 🟡 Vitest is set up (`npm test`, in CI) with tests for the tabletop's logic. Still no component tests, and the empty `src/tests/` folder is unused. | Add Testing Library and component tests (X.5). |
| 12 | `npm audit` reports 20 advisories in existing dependencies (including axios, react-router and vite; one critical). They predate the tabletop branch. | Run `npm audit fix` on its own branch and retest. |
| 11 | Local data: the review smoke test created `smoke_*` and `ui_tester_1214` users, three leftover "Smoke Campaign" rows, and a "Lost Mines Test" campaign in the local DB. | Ignore, or reset the DB. |
