# TV Remote Direct — v1.4.2 (new design, OwnTV evidence, IME typing)

Package `com.niteshkumar.tvremote.direct`, "TV Remote Direct", version
1.4.2 (versionCode 10). Personal use only: Nitesh's own Mi TV
Stick + TiviMate / OwnTV, on his own home Wi-Fi. This is the
v1.4.1 tree (the WORKING build — executor-separation fix, patched
androidLib pairing engine, TLS 1.2 + software identity) with the
interface rebuilt to Direction A (Wifi Remote organisation +
Material-3 green-dark tokens, three pages), the OwnTV launch
evidence folded in, and Type-on-TV rewritten onto the protocol
IME path. The pairing engine, TLS patches, service name
"atvremote", ports, executor fix, and diagnostics logging are
unchanged. Separate APK: `TVRemoteDirect-1.4.2.apk` (do not
confuse with the 1.3.0-diag `TVRemoteDirect-diag.apk`).

Third-party code in THIS build: the androidLib pairing/ssl/wire
sources listed in NOTICE (MIT, Copyright (c) 2024 Outofcontext
Team; licence text in LICENSE-androidtvremote.txt), plus the
protobuf-java 3.24.4 and BouncyCastle 1.70 jars in libs/ (Maven
Central, sha256-verified). The Direction A UI adaptation is
covered by the same MIT attribution (organisation followed, all
views reimplemented originally — see NOTICE). No code from Skiff
or any other repository was copied, and no proprietary app was
reverse engineered. All other Java is original, written for this
project. The command-session fix follows the open references in
PROTOCOL.md item 12 (behaviour only — no code copied). OwnTV
contributes only factual identifiers (its public package name and
an unproven launch candidate); no OwnTV code is included
(GPL-3.0 — studied read-only, see PROTOCOL.md item 13).

## What's new in 2.1.11 (vs 2.1.10) — manual keyboard only, no auto-pop

One change for the 2 Dec 2026 partner round (TV remote: why not
universal, and is its search worth keeping?): the Type dialog no
longer opens itself when the TV reports a text field. The v2.1.10
IME auto-open gate (ImeAutoOpenGate) is deleted — no auto-open
path survives. The dialog opens only from the manual Type toggle
or the number-pad keyboard key, exactly as before. Typing itself
is unchanged: opening the dialog still focuses its field and
opens the phone keyboard at once, and the Numbers keypad still
opens the phone's NUMERIC keyboard when the user taps Numbers.

## What's new in 2.1.10 (vs 2.1.9) — Type / search keyboard fixes

Three fixes for the 15 Nov 2026 report (cannot search on YouTube,
Prime Video and other apps through the text search box; the numbers
keypad has no phone keyboard):

- Type dialog auto-keyboard: opening the Type-on-TV dialog now
  focuses its field and opens the phone keyboard at once (window
  soft-input mode ALWAYS_VISIBLE + posted showSoftInput, the same
  150 ms pattern as the pairing code field). No extra tap needed.
- IME auto-open: when the TV reports a text field (field-20/22) —
  e.g. a search box focused in YouTube or Prime — the Type dialog
  opens itself. Guarded by ImeAutoOpenGate: at most once per IME
  report generation AND once per field, never over an open dialog,
  never while the activity is paused or finishing. A dismissed
  dialog never re-pops for the same field (the TV re-reports a
  field on every message, each with a newer generation). The
  manual keyboard key / Type toggle still open the dialog.
- Numbers keypad numeric keyboard: switching to the Numbers keypad
  now opens the phone's NUMERIC keyboard. A hidden 0dp EditText
  takes focus; each typed digit is sent to the TV via the same
  sendKey path as the tap buttons, and the field is cleared so
  typing stays fast. Switching back to the D-pad dismisses the
  keyboard. The tap digit buttons are untouched.

No channel, launch, mirror, HID, tilt, air-mouse, playback, audio,
or Remote-page changes. The auto-open / auto-keyboard behaviour is
code-verified only here (no TV on this network); the home test
decides.

## What's new in 2.1.9 (vs 2.1.8) — pairing fixes

Three pairing fixes for the 14 Nov 2026 home-test failures (stick moved
192.168.1.7 → 192.168.1.8; pairing to 192.168.1.8:6467 failed with a
TCP ETIMEDOUT and, on another attempt, TLS connected but no pairing
reply in 30s):

- Bounded connect: the lib `PairingSession.pair()` now connects with a
  10s timeout (create-unconnected socket + `connect(..., 10_000)`),
  matching the hand-rolled engine. The old one-argument createSocket
  had no connect timeout, so a sleeping Remote Service hung pairing
  until the OS timed it out (minutes).
- Pairing retry: `RemoteClient.startPairingLib()` retries the whole
  handshake up to 3 attempts (fresh session each time), 3s apart,
  logging "Pairing attempt N of 3…". A retry only happens when the
  attempt failed before the TV asked for its code.
- Multi-TV link offer: the v1.8.0 single-link offer only fired with
  exactly one saved TV AND exactly one discovered TV — with two TVs
  saved it never appeared, so the stick was added as a NEW unpaired TV
  and a fresh pairing was forced. Now any saved profile with no stored
  service name is offered (one candidate: Yes/No dialog; several: a
  pick list). The user picks; the app never auto-links. Linking
  records the name, moves the address, and connects with the saved
  pairing when the profile is paired.

No channel, launch, keyboard, filter, mirror, HID, tilt, air-mouse,
playback, or Remote-page changes. Pairing is still unverified live
here (no TV on this network); the home test decides.

## What's new in 1.4.2 (vs 1.4.1)

- Direction A redesign: three-page bottom navigation (Remote /
  Channels / Settings) with shared connection state — page
  switches never drop the session. Remote page: status pill,
  honest Opened/Typing-in line, five icon-only app tiles
  (original glyphs, no visible text, no brand logos), hero
  D-pad + Number Pad switch, Home biggest, volume + playback
  twin capsules, Type-on-TV, digits, and the real volume level
  from field 50. Channels page: search, list switcher, chips,
  favourites/recents, tap-to-switch, top strip with last-tapped
  channel, Back to Remote, and the selected player (tap it to
  open the Settings picker). Settings: pairing/IP, player
  picker, delays, playlist import, editable shortcut slots,
  Details log, Forget TV, licences.
- Player picker, equal options: TiviMate and OwnTV side by
  side in Settings, TiviMate the default, each with its own
  editable launch value; picking a player never resets an
  edited value. The open-by-hand-first fallback copy applies
  to both players equally.
- OwnTV: the bare-package launch value is REJECTED (home test
  30 Oct 2026: connection reset, TV back at Home, nothing
  open). OwnTV launch stays OFF by default — open OwnTV by
  hand first, full-screen, then channel taps type the number +
  OK (digits + OK per the OwnTV User Guide; no deep link
  exists in its docs). The launch value stays editable with an
  unproven intent: candidate (v2.1.7; the market:// form was
  removed after the stick routed it to Aptoide, 13 Nov 2026).
  Defensive logging: RemoteError
  and disconnect reasons are logged distinctly, and channel
  sequences abort instead of blindly re-sending digits after
  a drop. See PROTOCOL.md item 13.
- Type-on-TV rewritten: the IME feature is now negotiated
  (615) and text is sent as one RemoteImeBatchEdit with the
  counters echoed from the TV's field-20/22 report, refused
  until the TV reports a text field. This replaces key-press
  typing, which demonstrably does nothing on this protocol.
  The batch-edit payload encoding is EXPERIMENTAL and
  unproven until a home test shows text landing — see
  PROTOCOL.md item 13. The UI shows whether a text field has
  been reported, and warns that text may replace field content
  while the on-screen keyboard is open.
- Settings persistence fixed: shortcut-slot edits and the
  OwnTV launch value are now saved by every save path (they
  were previously held only in the editors and lost).
- Desktop tests: 95 checks (63 prior + 32 new: navigation,
  slot defaults, volume parsing, IME status/batch-edit
  encoding). No test edited silently; the test compile list
  now includes ShortcutSlots/NavState (the suite previously
  did not compile in this tree).

## What's new in 1.4.0 (vs 1.3.0-diag)

- Paired forever: launch auto-connect (one attempt) when paired;
  auto-reconnect up to 3 attempts (2s / 5s / 10s backoff) after an
  unexpected drop of an established session, using the pinned
  fingerprint, never re-pairing. Only a TLS handshake rejection
  offers "Pair again". Forget TV still clears everything behind
  a confirm dialog.
- One-click pairing: a single "Pair with TV" button; when the TV
  requests the code, the code field appears inline automatically
  (large, centred, auto-focused, keyboard open) with one
  "Confirm code" button; success auto-connects immediately.
- Visible connection states: "Paired", "Connected to \<TV name\>"
  (setup received, keys ready), "Waiting for the TV's setup…"
  (socket open, configure not yet received) — plus per-step log
  lines (configure-sent / configure-received / setActive-sent /
  start-received) so the home log proves the handshake order.
- Command-session fix from open sources only: RemoteConfigure now
  sends the full DeviceInfo field set both references send (model,
  vendor, unknown1 = 1, unknown2 = "1", package, version) instead
  of package + version only. The deadlock hypothesis (both sides
  waiting for the other's configure) was checked against the
  references and is WRONG — the TV sends first; our client was
  already correct there. See PROTOCOL.md item 12.
- Modern interface: one scrolling screen — Status card, Remote,
  Channels, Shortcuts & playback, Settings, Details (log hidden
  by default). Rounded tonal cards, status pill with dot + words,
  large D-pad, favourites-first channels. Every v1.2.0 feature
  kept (Type-on-TV, hold-to-repeat, app shortcuts, playback row,
  CH up/down, Menu, search, group chips, delay sliders,
  favourites/recents, reconnect).
- Player choice in Settings: TiviMate (ar.tvplayer.tv, default) or
  OwnTV (tv.own.owntv). Channel taps use the selected player's
  launch value; the app-link field stays editable. Numbers must
  match the selected player's own playlist order.
- Channel lists: the India full list (847 channels, exact file
  order of the iptv-org India playlist) is bundled and is the
  DEFAULT; the curated 65 stays as the other built-in option.
  The switch persists. The India list includes small, dead, and
  geo-blocked free-to-air entries — numbers follow the playlist,
  not a quality filter.
- Playlist import in Settings: paste an M3U link (downloaded over
  HTTPS) or pick an .m3u file on the phone. Same parse rules as
  the built-in lists; imported channels replace the list, are
  persisted, and "Restore curated 65 channels" brings back the
  curated list. No channel-count cap. Favourites, recents, and
  number changes keep working on every list.

## What's new in 1.3.0-diag (vs 1.2.0)

- Pairing engine: patched androidLib PairingSession (TLS 1.2
  forced, software PKCS#12 identity, service name "atvremote",
  30s step timeouts + receive diagnostics, engine identity line
  in the Pair log). See PROTOCOL.md item 11 for the patches and
  for what a silent TV would still leave open (the client
  certificate hypothesis).
- The home test must start with Forget TV, then Pair, and the
  pasted log must include the engine line, the TLS lines, and
  the 30s diagnostics (messages/bytes) — plus whether the TV
  code popped up.

## What's new in 1.2.0

Best-of-all daily-use build, evaluated from the eight remote apps in
the source-design list (see "App evaluation" below). Protocol, TLS
identity, ports, pinning, diagnostics, and channel data are
unchanged; pairing is the same hand-rolled implementation as v1.1.1
(the MIT androidLib pairing path was evaluated and deliberately NOT
integrated — see PROTOCOL.md item 10). Added, all reimplemented
originally in code-built views:

- Type-on-TV: a text field + Send on the Remote screen. Text is
  sent as individual SHORT key presses (letters, digits, space and
  basic punctuation, lower-case) — best-effort, labelled in the UI.
  The protocol IME message path is NOT used (bodies undocumented).
- Hold-to-repeat: holding a D-pad arrow, volume, or channel key
  repeats it (first repeat after 400 ms, then every 250 ms); short
  taps still send once.
- App shortcuts: YouTube, Netflix, Prime Video, Hotstar via the
  app-link URLs the Wifi Remote reference documents — best-effort,
  labelled in the UI.
- Playback row (previous / rewind / play-pause / fast-forward /
  next), Channel Up/Down, and a Menu key, using Android KeyEvent
  codes.
- Channel taps now log "Going to <name>", and the Channels header
  states the open-TiviMate-first rule in plain words.
- Pairing code copy: the code is shown by the TV itself over
  whatever is playing — the Home screen is not required for
  pairing (see PROTOCOL.md, "Pairing code display"). The timeout
  guidance no longer tells the user to stay on the Home screen.
- Design polish, original throughout: D-pad arrows enlarged to
  64dp (72dp OK centre kept), dark theme + amber accent + 48dp+
  targets unchanged, favourites/recents-first ordering unchanged.
  Every graphic in the build is original — colours and text glyphs
  drawn in code. No icon, drawable, layout XML, colour token set,
  or artwork was copied from any app or repo.

## App evaluation (30 Oct 2026, GitHub API, re-verified live)

| App | Licence | Stars | Last push | Verdict |
|---|---|---|---|---|
| tronikos/androidtvremote2 (Python) | Apache-2.0 | 136 | 2026-10-05 | Best protocol reference; .proto + tests are this app's spec. Not app code. |
| outofcontextapps/androidtvremote — Wifi Remote (Android) | MIT | 3 | 2026-07-20 | **Best overall pick.** Only Android app on the list with pairing + remote + quick-access mapping; Java/Kotlin, minSdk 24. Pairing path not integrated as-is (see PROTOCOL.md item 10). |
| yogeshpaliyal/skiff (Kotlin/Compose) | **None — no LICENSE file** | 42 | 2026-10-23 | Best feature/design reference only. Zero code copied (unlicensed). |
| erodriguez/gtv-remote (Python CLI) | Unverified (GitHub API 404; PyPI 0.2.0 exists) | — | — | Excluded from code use; CLI harness idea only. |
| louis49/androidtv-remote (Node.js) | MIT | 88 | 2023-07-06 | Stale; protocol cross-check only. |
| Harsh3341/stblab (C#) | MIT | 0 | 2026-10-16 | .proto notes only. |
| nicolas-mvd/bareremote (native Java) | MIT | 0 | 2026-10-23 | Minimal no-Gradle build model + uncluttered screens; design reference. |
| Home Assistant androidtv_remote | Apache-2.0 (project) | 91,847 (core repo) | 2026-10-30 | Authoritative contract confirmation only. |
| Google TV app | Closed | — | — | Clarity/features reference only; no code. |

Licence boundary (unchanged by the personal-use clarification):
personal use does not authorise copying unlicensed code or assets.
MIT/Apache-2.0 code may be used only with attribution + licence
text; code from repos with no licence or an unverified licence must
not be copied in any form — features and design ideas from those
apps are reimplemented originally only. No library code was used in
this build, so no NOTICE file is needed; the one exception is the
documented key-code values and app-link URL strings, which are
protocol facts read from specifications, not copied code.

## What's new in 1.1.2-test (service-name test variant, separate APK)

A test-only variant built from the v1.1.1 state, shipped as the
separate file `TVRemoteDirect-service-name-test.apk` (versionCode 5,
versionName 1.1.2). The ONLY behaviour change is the pairing
service_name sent in PairingRequest: `com.github.kunal52/androidTvRemote`
instead of `atvremote` — the value used by the MIT-licensed
outofcontextapps/androidtvremote androidLib, whose notes say the
original app paired successfully with it. No code was copied; only
the one constant changed, and the PairingRequest log line now shows
the service name in use so the home test can confirm which variant
ran. Everything else (UI, TLS fix, diagnostics, framing, secret
formula, channels) is identical to v1.1.1, and the main
`TVRemoteDirect-debug.apk` file remains v1.1.1. This variant is an
UNVERIFIED A/B test, not a correction: `atvremote` is the documented
polo value (see PROTOCOL.md item 9). Home-test meaning: if the TV
answers with this name after staying silent with `atvremote`, the
name was the cause; if it stays silent, the name is ruled out. Test
v1.1.1 diagnostics first, then this variant only if v1.1.1 shows no
reply at all. Do not upload this variant to Drive; Drive stays on
v1.1.1.

## What's new in 1.1.1

Diagnostics only, no protocol change: the pairing-step timeout is
now 30 seconds (was 15), and the pairing log now counts the framed
messages and bytes received and the field numbers seen, so a timeout
can be told apart from "no bytes at all arrived" versus "messages
arrived but none was the expected reply". A timeout now says in
plain words that the TV accepted the secure connection but sent no
pairing reply, and to wake the TV and stay on the Home screen. Home
evidence: the v1.0.1 TLS fix is confirmed (the handshake now
passes), but the TV then sends nothing back after PairingRequest —
see PROTOCOL.md item 9. The cause (Remote Service asleep/disabled
versus app-side) is unverified until the home test with these
diagnostics.

## What's new in 1.1.0

Design only, per DESIGN.md: dark theme with an amber accent, Channels /
Remote / Pair screens, a status pill with words plus a Reconnect button,
search with All / Favourites / Recent / group chips, Favourites and
Recent sections, large D-pad and digit grid, timing sliders showing
values in ms with a Reset action, and a collapsible log. Protocol,
TLS identity, ports, pinning, and channel data are unchanged. The new
layout is unverified on a real phone screen — no device or emulator
here — and pairing/TV control are still unverified until the home test.

v1.0.1 fixes the v1.0.0 home-test TLS handshake failure (see
"Forget TV first" below and PROTOCOL.md): both sockets now force
TLS 1.2, and the client identity is a software RSA keypair with a
hand-written self-signed certificate instead of an AndroidKeyStore
key. The fix is UNVERIFIED until retested at home — no TV here.

## What it does

- Pairs once with the TV using the Android TV Remote v2 pairing
  protocol (port 6467, mutual TLS 1.2 only, 6-character code shown
  on the TV). The client certificate belongs to a software RSA
  keypair in an app-private PKCS#12 file; the TV's certificate
  fingerprint is pinned and checked on every later connection.
  The pairing log shows the enabled TLS protocols and cipher
  suites (names only) to help diagnose handshake failures.
- Sends D-pad, Back, Home, Enter, volume and digit keys over the
  command connection (port 6466) as single SHORT key presses;
  holding an arrow, volume, or channel key repeats it. Playback,
  Menu, and Channel Up/Down keys are also available.
- Type-on-TV: text sent through the TV remote keyboard (IME) path
  as one batch edit, once the TV reports a text field (EXPERIMENTAL
  encoding — unproven until a home test shows text landing).
  App shortcuts (five icon-only tiles + editable Netflix/Hotstar
  slots) send best-effort app links.
- Shows all 65 channels from `world-plus-hindi-best.m3u` (name, group,
  logo, TiviMate number). Tapping a channel sends the best-effort
  TiviMate launch, waits, then the number keys and Enter.
- Long-press a channel to change the number TiviMate uses for it
  (saved on the phone; the playlist order is never overwritten).
- Answers the TV's ping messages so the connection stays alive, and
  negotiates features (keys, power, volume, app links only — no
  voice/keyboard features).

## Home test steps (nothing here was tested on a real TV)

Do these on the phone, on the same home Wi-Fi as the Mi TV Stick,
with no laptop running anything. Install `TVRemoteDirect-1.4.0.apk`
over the 1.3.0-diag build (same signer, so it updates in place and
keeps the pairing).

A. Paired forever — do these first, before any new pairing:
1. Open the app fresh over the diag build. It should say "Paired"
   and connect itself WITHOUT asking you to pair again. Paste the
   status line + the first log lines.
2. Kill the app (swipe it away) and reopen it. It should still say
   "Paired" and connect itself.
3. While connected, turn the TV off / disconnect its Wi-Fi, wait,
   then turn it back on. The app should reconnect itself (up to 3
   tries) without re-pairing. Paste the log if it does not.
4. Only if the status says the TV rejected the phone's identity:
   tap "Pair again" and pair fresh (see B).

B. One-click pairing (only after Forget TV, or on a fresh install):
1. Tap **Forget TV** (confirm), then tap **Pair with TV** — one
   button, with the TV IP already filled in.
2. The TV shows a 6-character code over whatever is playing — the
   Home screen does not need to be open. The code field appears in
   the app by itself, with the keyboard open. Type the code and tap
   **Confirm code**. The app checks the code locally first: if it
   says "Code does not match", re-read the code on the TV — nothing
   was sent. If pairing succeeds, the app connects itself at once
   (no second tap) and the status says "Connected to \<TV name\>".
3. If keys do nothing, open **Details** and paste the log — the
   RemoteConfigure / setActive / RemoteStart lines show exactly
   how far the handshake got. If the log has the "did not offer
   key or app-link support" warning, clear the Android TV Remote
   Service storage on the TV (Settings → Apps) and pair again.

C. Channels:
1. With TiviMate open on the TV, try the D-pad and Back in the app.
2. Tap ONE named channel. Watch whether TiviMate opens (if it was
   closed), the digits land, and the channel changes.
   - If TiviMate does not open at all: the launch is best-effort and
     unverified. Open TiviMate by hand first, then tap the channel
     again — digits only work with TiviMate in the foreground.
   - If the wrong channel opens: the app's numbers must match
     TiviMate's playlist order. The default list is now the India
     full list (847) — if TiviMate loads a different playlist,
     switch to "Curated 65" in Settings, or import TiviMate's own
     M3U link/file in Settings. Long-press a channel in the app to
     set the number TiviMate actually uses.
   - If digits are missed: raise "Launch wait" and/or "Digit gap"
     in Settings, tap Save settings, and try again. Record the
     values that work — they are starting estimates, not guarantees.
3. OwnTV: pick "OwnTV" in Settings → Player, then tap a channel.
   If OwnTV does not open, that is the same best-effort limit as
   TiviMate — open OwnTV by hand first. OwnTV's channel numbers
   must match OwnTV's own playlist; import that playlist in
   Settings if the numbers do not line up.
4. **Forget TV** clears the phone's client identity (software
   certificate file + old AndroidKeyStore entry), the pinned
   TV fingerprint, and the pairing state. Pair again afterwards.

## If pairing fails

- "TLS handshake failed": phone and TV are not on the same network,
  the TV's Remote Service is off/out of date, or the ports are
  blocked. Check the IP and that both devices are on home Wi-Fi.
  If it still fails after Forget TV + fresh pair, report the
  EXACT error text from the status line plus the "TLS:" lines
  from the pairing log (enabled protocols and cipher suites) —
  that is what distinguishes a network problem from a TLS
  version/key problem.
- "Timed out waiting for …": the TV accepted the connection but
  stopped answering. Try again; if it repeats, restart the stick.
- "TV reported an error (status 402)": the secret was rejected —
  pair again (section B above) with a fresh code.
- "TV certificate does not match": the TV's certificate changed
  (or a different TV answered). Use Forget TV and pair again.

## Limits (stated plainly)

- Pairing, key sending, app launch, and channel changing were NOT
  tested here: this machine is not on the home Wi-Fi and there is
  no TV here. Pairing itself WAS verified at home with the
  1.3.0-diag engine this build keeps; keys/channel-switching,
  the new layout, auto-connect, and auto-reconnect are UNVERIFIED
  until the home test above.
- The player launch values (`ar.tvplayer.tv`, `tv.own.owntv`) are
  best-effort and unverified; the launch message shape is
  verified, the values are not. The field is editable in Settings.
  If a player does not open via its launch value, open it by hand
  first — no deep link is invented here.
- No automatic TV discovery: no mDNS service type was verified, so
  the TV is found by IP only.
- The app cannot see the player's screen state. Digits only work
  when the selected player is in the foreground on its channel list.
- The bundled India list (847) includes small, dead, and
  geo-blocked free-to-air entries; it is the playlist's file
  order, not a quality filter. Use search for large lists.
- Channel logos need internet on the phone; a failed logo never
  blocks key sending.
- Debug-signed with the same keystore as the diag build
  (`debug.keystore`, signer SHA-256
  8603bc132d9643cb32c5ab8007fe0889defe99009e74d5682e49249ae9850402),
  so v1.4.0 updates over 1.3.0-diag in place. No release keystore
  was touched.

## Rebuild

`./build.sh` (manual aapt2/javac/d8/zipalign/apksigner pipeline —
Gradle cannot run in this sandbox). It regenerates
`assets/channels-curated.txt` (65) and `assets/channels-india.txt`
(847) from the M3U playlists, then writes
`~/workspace/your_files/tv-remote-direct/TVRemoteDirect-1.4.0.apk`.

Desktop protocol tests (no TV, no Android): compile the `proto`
sources, `SelfSignedCert.java`, `Channel.java`, `ChannelStore.java`,
the androidLib sources, and `test/TestMain.java` with plain javac
(UTF-8), with stub `android.util.Log` / `android.os.Build` classes
and `android.jar` on the classpath (the vendored library calls
`Log.d`, which is a stub in android.jar), and run `TestMain`. They
check varint round-trips, exact wire bytes for the pairing
handshake and key messages, the full RemoteConfigure DeviceInfo
field set, framed-reader reassembly, the pairing-secret
construction, the self-signed certificate (parses, RSA-2048,
self-signature verifies, validity, serial, DER round-trip), the
M3U import parser (last-comma names, EXTVLCOPT skipping,
(NNNp) stripping, serialize/load round-trip), and the
auto-reconnect policy (3 attempts, 2s/5s/10s). 59 checks, all
passing at v1.4.0 (the configure test was updated for the new
field set; no other expectation changed silently).

