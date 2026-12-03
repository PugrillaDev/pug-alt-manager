# Changelog

All notable changes to Pug Alt Manager are documented here.

## 1.3.1 - 2026-12-03

### Fixed

- Cookie login follows Microsoft's redirect chain through `login.microsoftonline.com` instead of assuming two redirects after the Xbox login URL.
- Each cookie login keeps its own cookie store, respects cookie domains, paths and expiration, and applies cookies returned during sign-in.
- Xbox callback parsing supports URL-encoded query or fragment parameters, unpadded Base64, and reordered JSON fields.
- Cookie files preserve empty values and support UTF-8 byte order marks, HttpOnly rows, and Windows, Unix or classic Mac line endings.
- Microsoft sign-in pages, rate limits, and service failures produce distinct messages without logging authentication secrets. Accounts requiring browser interaction can use Microsoft Browser sign-in or freshly exported cookies.

## 1.3 - 2026-10-28

### Added

- Per-account SOCKS5 or HTTP proxy for server joins, with Paste for host:port:user:pass and user:pass@host:port, and a Test button that shows the IP servers will see
- IP lock: reserve the IP an account is on (or its proxy's) so no other account can join a server from it, and the locked account cannot join from any other IP; checked before every join and ban check
- Proxies also carry server list pings for the signed-in account
- IPs and proxy addresses stay blurred until clicked, and lock and proxy messages never print an IP, so they stay off streams and screenshots
- Lock an unlocked repository again, and set, change, or remove a repository password from Manage repository
- Capes screen listing every official cape the account owns (Migrator, anniversary, event capes, ...), with click-to-wear and unequip
- Flat front-view skin preview on the account and skin screens; Mojang and OptiFine capes shown on the account screen
- OptiFine cape editor button that signs the account in with Mojang and opens the editor link, matching OptiFine's own flow
- Paste a bare Minecraft access token as a Session account; the profile name and UUID are looked up automatically
- Paste button for Microsoft refresh tokens on the Browser tab
- Copy token and Copy UUID buttons, plus session expiry, ban state, creation, and last-use details on the account screen
- Keyboard navigation in the account list: arrows move the highlight, Enter logs in, Delete removes, Ctrl+A selects all, Enter unlocks a locked repository
- Shift-click selects a range, Ctrl-click toggles single accounts, and the selection anchor follows the last click
- Head of the signed-in account on the main-menu button and next to the "logged in as" text
- Cookie file paths may point at a folder; every file inside is imported
- Enter submits and Tab switches fields on the add, create, manage, and skin screens
- Search placeholder, filtered counts in the header, and status messages for imports, exports, moves, and deletions

### Changed

- New interface in the Pugrilla style: Inter text, rounded dark panels, lavender accent, and the pug mark
- Main screen with Repositories, Accounts, and Details panels and a dock for search and actions; narrow windows fold the side panels into the dock
- Account, preferences, add-account, repository, skin, and cape screens rebuilt as pages with cards, labelled fields, settings rows, and toggle switches
- Confirmation dialogs, tooltips, and status messages restyled to match
- Redesigned account rows: wider list that scales with the window, type and ACTIVE badges, cleaner status and ban labels
- Redesigned repository rows with lock state, and friendlier sort names such as "Newest first" and "Unbanned first"
- Name sorting ignores case; ban sorting orders unbanned, unchecked, temporary, and permanent bans consistently
- Changes are saved about five seconds after they stop instead of after two minutes
- Deleting selected accounts asks for confirmation; moving to the current repository is skipped
- Hypixel unban detection uses the successful connection event instead of matching a specific chat message
- Clearer labels, hints, and error messages across every screen

### Fixed

- Shift-click range selection no longer drops the anchor account when selecting upwards
- Scroll-bar dragging works again after clicking an account or repository row
- Returning from a dialog or child screen keeps the list scroll position
- Relative times roll over at exact minute, hour, and day boundaries
- Ban-check network output goes to the log instead of standard output
- Mojang capes cached before 1.3 are refreshed once, so capes no longer stay hidden for a day on existing accounts

## 1.2.3 - 2026-10-23

### Fixed

- Replace the centered session toast with a small ACTIVE badge on the account matching Minecraft's actual session
- Show checking, refreshing, and authentication failures inside the affected account row; unrelated notices use a reserved footer below the list
- Restore the most recently used account across repositories at startup instead of the last highlighted account
- Leave the launcher session unchanged when no account has been used, or when the last-used account cannot be restored; never choose a never-used fallback
- Keep browsing selection independent from the active session and from in-flight authentication
- Record and persist last-used history only after a session is successfully applied; automatic startup restore does not change that history
- Clear progress from superseded requests and handle activation failures without leaving misleading success state

## 1.2.2 - 2026-10-23

### Fixed

- Render player heads at full opacity independently of account-row selection and hover opacity
- Preserve the skin's own transparent hat pixels without making opaque hair translucent or washing out face colors
- Verify production-rendered pixels against a cached skin across normal, hovered, and selected account rows

## 1.2.1 - 2026-10-23

### Fixed

- Prevent a startup crash when restoring a saved account selection before the storage manager finishes construction
- Treat unexpected runtime failures as program errors instead of attempting database recovery or reporting account corruption
- Remove the misleading instruction to delete account data when loading fails

### Verified

- Regression test reproduces the 1.2 crash using real manager construction and a populated account database
- All 34 regression tests pass; the production Forge client starts and restarts with a populated account database and restores the selected account
- Test account storage is isolated from the user's APPDATA directory

## 1.2 - 2026-10-23

### Added

- Shared player-head cache by UUID, persistent texture metadata, Minecraft's cached skin images, background refresh, and failure cooldowns
- Session validation before account activation, expiry-aware refresh, and automatic recovery after invalid-session disconnects
- Explicit progress and failure messages for login and refresh operations
- Backup recovery for damaged account databases while preserving the damaged file

### Fixed

- Apply a session once after authentication finishes; ignore obsolete switch results and duplicate clicks
- Serialize refresh requests for each account and keep session changes on the Minecraft client thread
- Refresh Microsoft browser accounts without depending on the callback server's previous port; persist rotated refresh tokens
- Save the auto-refresh preference and other changed settings across restarts, including compatibility with older databases
- Open account lists at the top; use the displayed sort/filter order for scrolling and range selection
- Clear the stored search when Escape clears the search field, and avoid sorting the full list every tick
- Clear stale account selection after deletion and prevent operations on locked repositories
- Cancel account moves on Escape, prevent moves into locked repositories, and register imports only after parsing succeeds
- Use the checked account's session for ban checks, handle compression correctly, close timed-out checks, and display permanent bans correctly
- Avoid recording unrelated server disconnects as successful Hypixel ban checks
- Fix skin copying when no integrated server exists, bound HTTP requests, and handle error statuses before parsing response bodies
- Validate browser OAuth state, restrict the callback listener to loopback, and respond to failed callbacks
- Mask account secrets in input fields and remove access tokens and recursive repository output from diagnostics
- Accept valid usernames containing leading, trailing, or repeated underscores; preserve separators in pasted passwords
- Handle malformed cookie rows, HttpOnly cookies, Windows newlines, and lookalike domains
- Restore credential-login cookie state on every exit, release task locks on scheduling failures, and return UI changes to the client thread
- Validate stored collection and payload lengths before allocation
- Derive installer and verification artifact names from the project version; back up old Pug Alt Manager JARs outside the active mods folder

## 1.1 - 2026-09-10

### Security

- Protect Minecraft access tokens inside the password-encrypted account payload for encrypted repositories
- Prevent plaintext-token legacy databases from being copied into new backups before migration
- Mask repository creation and unlock password fields while they are rendered

### Fixed

- Stop retrying failed or unavailable player-skin requests every render cycle
- Keep all profile and skin discovery work off the render thread

## 1.0 - 2026-09-02

### Added

- Complete readable Java source for the original mod-owned classes
- Semantic class, field, method, and enum names
- Reconstructed lambda bodies and compiler-generated control flow
- Reproducible ForgeGradle 2.1 build for Minecraft 1.8.9
- Gradle wrapper, repository documentation, verification scripts, and contribution templates
- Pug Alt Manager branding and `dev.pugrilla` package namespace
- Feature-oriented account, authentication, client, GUI, network, skin, storage, and utility packages
- Non-destructive migration from legacy `.micsaltman` account storage to `.pugaltmanager`

### Verified

- Production JAR reobfuscation
- Original 78-class artifact footprint
- Removal of the original `f75` package and decompiler placeholders
- Successful isolated Forge client initialization
