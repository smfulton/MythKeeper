# MythKeeper: Public URLs & Anti-Enumeration Plan

_Feature X.21 in [FEATURE_MAP.md](FEATURE_MAP.md). Written 2026-12-15. Status: ✅ built 2026-12-18 on `feature/public-ids`. X.15 added the limits of E4 (not on refresh or 404s) and on invite codes (E5). Checked end to end 2026-12-21 on `feature/public-id-check` (step 9). Only E3 is open: it needs working email, so it comes after X.14._

## Why

Before this feature, URLs and API paths used database numbers: `/campaigns/14/live`, `/api/v1/campaigns/14/npcs/52`.
Access was already enforced on the server (`campaignService.getAccess` on every campaign request), so
this was **not** a hole. Changing the IDs is about two things:

1. **Information leaks.** Counting numbers reveal how many campaigns, users and maps exist and how fast
   they grow. Non-members get **403** for a campaign that exists and **404** for one that doesn't, so
   anyone signed in can find out which campaign numbers are real.
2. **Polish.** A public service should have stable, shareable links that don't look like table rows.

Obscurity is a **second layer**. Every rule below assumes the permission checks stay exactly as they are.

## Goals

- Users never see a database ID anywhere: page URLs, API paths, JSON responses, WebSocket topics,
  image URLs or error messages.
- Links stay the same when a campaign is renamed.
- A user can't tell "doesn't exist" apart from "not yours".
- Sign-in and sign-up don't reveal which accounts exist beyond what is unavoidable.
- No big-bang rewrite: numbers stay as the internal primary and foreign keys.

## Design

### Public IDs

- Each user-facing table gets a `public_id`: 12 characters from a 58-character alphabet with no
  look-alikes (`0 O I l` removed). That is about 70 bits from `SecureRandom`, far too many to guess.
  The column is `CHAR(12) UNIQUE NOT NULL` and indexed. It is created in the entity (`@PrePersist`),
  never changes and is never reused.
- Tables that get one: `campaign`, `player_character`, `npc`, `location`, `quest`, `game_session`,
  `campaign_map`, `map_token`, `live_session`, `live_message` and `campaign_invite` (as its id, separate
  from the invite code). There is no uploaded-files table: a map is its file, so the map's id is used in
  image URLs. `app_user` needs none, because users are only ever known by their username; the numeric
  id was removed from the user response.
- The bigint `id` stays the primary key and every foreign key, so joins, indexes and migrations
  don't change.
- One shared helper, `PublicIds.newId()`, and an annotation for ids coming in: `@PublicId(Npc.class) Long npcId`
  works on path variables, request parameters and body fields, and hands the service the database id. An
  unknown id becomes one that no row has, so the service still checks access first and answers 404.

### Readable campaign URLs

- Page URLs: `/c/k3x9QvT2mbZp/curse-of-the-hollow-king`. The slug comes from the current name and is
  only decoration: the app looks up the campaign by public ID and ignores the slug.
- If the slug in the address is wrong or old (after a rename), the page silently replaces it with the
  right one (`navigate(..., { replace: true })`). Old links keep working.
- Items open inside the workspace as `/c/{campaign}/{slug}/npcs/{npcPublicId}`, so an NPC, quest or
  session can be linked directly.
- Live: `/c/{campaign}/{slug}/live`.
- The API stays plain: `/api/v1/campaigns/{publicId}/npcs/{publicId}`. Slugs are for pages only.

### Same answer for "missing" and "not yours"

- `getAccess` throws `CampaignNotFoundException` (404, "Campaign not found") for non-members too.
- The same goes for any item that is GM-only or belongs to another campaign. A GM-only NPC requested by a
  player returns 404, not 403.
- 403 stays only where the user **can** see the thing but not change it, for example a player
  editing an NPC that is visible to them. That reveals nothing new.
- WebSocket: subscribing to another campaign's topic is refused with the same generic error.

### WebSocket topics

- `/topic/campaigns/{publicId}/live`, with the regex in the subscription check updated to match.
  Events carry public IDs only.

### Images and uploads

- Image URLs use the file's public ID: `/api/v1/campaigns/{c}/maps/{mapId}/image`, never a
  storage number or a disk path. They are still checked against membership (as now).
- Stored file names on disk or S3 (X.11) are random and never come from the user.
- Responses set `Cache-Control: private` and `Content-Disposition` with a safe name.

### JSON responses

- DTOs expose `id` = the public ID (string). The bigint never leaves the server.
- `NoDatabaseIdsTest` follows every type the controllers return or accept, and the live events. It fails
  if one has a number called an id, or takes one without `@PublicId`.
- `EveryAddressTest` calls every address the app has with real data and fails if a database number is in an answer,
  a header, a notification or a live event. It takes the addresses from the app, so a new one is checked too, and
  fails until a new request body has an example in it.
- Live messages were ordered by their number in the app; they are now ordered by time.
- The frontend types change `id: number` → `id: string`. TypeScript then points at every place that
  needs updating.

## Related enumeration fixes (same feature)

| # | Fix | Today |
|---|---|---|
| E1 | 404 for non-members, as above | 403 "Not a campaign member" |
| E2 | **Login timing:** for an unknown username, still run a BCrypt check against a dummy hash, so the response takes the same time. A disabled account is only mentioned after the right password | Returns at once for an unknown user, so a stopwatch reveals real usernames |
| E3 | **Sign-up:** "username taken" can't be hidden (people pick usernames), but "email already exists" can: once email exists (X.12), say "check your email" for both cases and send a "you already have an account" mail | Says "Email already exists" |
| E4 | **Rate limits** (with X.15) on login, register, refresh, invite joins and 404s per user / IP, so guessing is slow even where a leak remains | None |
| E5 | **Invite codes:** check the length and alphabet give at least about 40 bits; limit join attempts per user (E4); expired and revoked codes give the same message as wrong ones | ✅ 50 bits, 10 tries in 15 minutes, and one answer for wrong, revoked and expired codes |
| E6 | **Error bodies:** a generic message for 500s and no stack traces, SQL or class names in production (`spring.web.error.include-*`) | ✅ Off in every profile; 500s answer with an error code (X.13) |
| E7 | **Swagger UI off in production** (`springdoc.api-docs.enabled=false` in the prod profile) or behind a sign-in | ✅ Off in the prod profile |
| E8 | **Usernames in URLs:** `/members/{username}` stays (usernames are public inside a campaign), but only members can call it, with 404 otherwise | Member-only |
| E9 | **Security headers** for public production: CSP, `X-Content-Type-Options`, `Referrer-Policy: same-origin` (so campaign URLs aren't sent to other sites), HSTS | Set on the API. The page that serves the built frontend needs its own (X.14) |

## Migration (V18)

V18 adds `public_id` to each table, fills existing rows with random values from the same alphabet, and
makes it `NOT NULL` and `UNIQUE`. A small PL/pgSQL function generates them and is dropped afterwards.

Because there were no outside users yet, it is one release: numeric ids stopped working at once, in the
API and in page links.

## Build steps (one branch: `feature/public-ids`)

1. `PublicIds` helper and alphabet, plus tests (length, alphabet, no collisions in 1M ids).
2. V18 migration and the `publicId` field on every entity, plus `find...ByPublicId` repository methods.
3. Services and controllers take public IDs. `getAccess` returns 404 for non-members (E1). Update the
   permission tests.
4. DTOs expose public IDs, plus the "no numbers in responses" test.
5. WebSocket topic and subscription check.
6. File and image URLs.
7. Frontend: `id: string`, `/c/:publicId/:slug?` routes, slug fixing on load, item deep links.
8. E2 login timing, E6 error bodies, E7 Swagger off in prod, E9 headers. E3–E5 go with X.12 and X.15.
9. Smoke test: walk every page and API as a member, a non-member and a signed-out user. Check that
   no number shows anywhere (scan responses for `"id":\s*\d`), and that 404 is identical for
   missing and forbidden.
   ✅ `EveryAddressTest` does this for the API on every test run: an outsider gets the same 404 for a campaign and for
   nothing, someone else's things are nothing in one's own campaign, what is hidden is nothing to a player, and
   without signing in nothing answers. It found error messages such as "Location not found in this campaign: 52"
   (the number for something real, -1 for nothing), now without the number.

**Size:** L. It touches every controller, but each change is small.
**When:** before X.14 deployment and before inviting anyone outside your group. Ideally
right after 5.0 claimable characters, so new features are built on public IDs from the start.

## Not doing

- Hiding usernames. They are how players find each other, and they are only visible to campaign members.
- Encrypting or hashing the numeric IDs (Hashids and similar). They decode easily, and a stored random
  ID is simpler and safer.
- UUIDs in URLs. They work, but they're 36 characters long. 12 random characters are enough and look better.
