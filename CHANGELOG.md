# Changelog

Changes to the client since it was imported from Moparisthebest's 317 release, grouped into the
phases they were made in.

## Phase 1: Java 25 and the build

- The build targets Java 25, pins every plugin version, and requires JDK 25 or newer.
- Added a Maven wrapper. `package` copies the runtime libraries into `target/lib`, so `java -jar`
  works straight away.
- Removed commons-math3 and commons-collections4. Upgraded commons-compress from 1.20 to 1.28.0,
  which fixes known vulnerabilities.
- `IsaacRandom` replaces commons-math3's `ISAACRandom`, and reproduces its output exactly,
  including its seeding. That seeding pads a short seed differently from classic 317 ISAAC, so a
  server has to use the same rule.
- `LruCache` replaces `LRUMap`.
- The window is created on the Swing event thread, and every thread now has a name.
- Network and file streams are closed on every path, using try-with-resources.
- Switch statements were converted to arrow form (checked against the compiled bytecode), along with
  switch expressions and `instanceof` patterns.
- Removed the dead `initApplet` and the decompiler banners.
- The client now starts with default settings when launched without arguments.
- Added unit tests.

## Phase 2: Rendering

- Each region used to be copied straight onto the canvas from both the game loop and the title-flames
  thread, with no locking. Now every region is copied, under a lock, into one frame image that the
  client keeps.
- `present()` shows that frame through a double-buffered `BufferStrategy` and recovers if the buffer
  contents are lost.
- The error screen and the loading bar draw into the frame too.

## Phase 3: Window scaling

- The game still renders at 765×503, but the window can be resized or made fullscreen. The image
  scales to fit and keeps its shape, with black bars filling any leftover space.
- Whole-number zooms use nearest-neighbor scaling to stay sharp; other sizes are smoothed.
- Mouse positions are converted back to game pixels using the centre of the pixel under the cursor,
  which matches how the scaler draws. Hovering over the bars counts as leaving the game, and clicks
  there are ignored.
- The window can't shrink below 1×. `-Dclient.scale=<n>` opens it zoomed.

## Phase 4: Bug fixes

- `OnDemand.request()` checked its bounds with `>` instead of `>=`, so requesting the index equal to
  the array length threw instead of being ignored.
- Every connection gives up after 10 seconds if the server doesn't accept. The update-server
  handshake has a 10-second read timeout too; before, a silent server hung that thread forever.
- Closing the window no longer freezes the UI thread for 5 seconds, and shutdown runs only once.
- Input is passed safely from the UI thread to the game loop:
  - clicks are handed over under a lock, so none get lost
  - key-queue and mouse fields are `volatile`
  - held-key state is published every tick
- Packets bigger than the 5,000-byte receive buffer grow the buffer instead of logging you out.
- After a successful reconnect, `tryReconnect()` closed the connection it had just opened, leaving
  the player connected but frozen. It now closes the JAGGRAB socket, as the original client did.
- Error handling: all 59 broad `catch` blocks were reviewed.
  - Catches around `Thread.sleep` now catch `InterruptedException` only.
  - `close()` calls are null-checked.
  - Dead applet `getParameter()` fallbacks were removed.
  - Catches that keep a thread or frame running now log the exception with its stack trace,
    through a small `Log` class on `System.Logger`.
  - The deliberate ones are commented.

## Phase 5: Sound

- Sound effects and music were generated, then only written to files in the cache folder. Nothing
  played them. The new `AudioPlayer` plays them with Java Sound:
  - Sound effects play from memory.
  - Area music loops, and fades out over one second when the song changes. Jingles play once.
  - The in-game volume settings work for both.
  - Audio runs on two background threads, so opening devices or fading never stalls the game, and
    a fading song never delays a sound effect.
  - With no audio device, the client logs one warning and stays silent.
- Songs in RMID format (RIFF-wrapped MIDI, which Java can't read directly) are unwrapped first.
  Song 24 in the 317 cache is one of these.
- `SoundEnvelope` now starts with a default shape. Without one, two of the 1,382 sound effects in
  the cache failed to generate.

## Phase 6: Overhead chat, health bars and head icons

### Overhead chat and health bars

- In combat, overhead chat was drawn over the health bar, because chat is anchored at the top of the
  head and the bar only 15 units above it. While the bar is showing, chat now moves up to clear the
  bar and any head icons or hint arrow, leaving one clear pixel row. Outside combat it stays exactly
  where it was.
- The chat-effect adjustments for wave, wave2, shake, scroll and slide were written to the next,
  unused message slot. They never applied, and with 50 messages on screen they ran past the end of
  the arrays. They now apply to their own message.
- The clearance above the health bar allows for each effect's movement (up to 5 px for wave, 7 px
  for shake).

### Head icons on the 377 cache

- The 377 cache has no `headicons` sprite set. It splits them into `headicons_pk`,
  `headicons_prayer`, `headicons_hint` and `overlay_multiway`. The client found nothing, so the first
  skull, prayer, NPC head icon, hint arrow or multi-combat area crashed it.
- The new `HeadIcons` loader rebuilds the 317 icon slots from the 377 sets, matched by comparing the
  sprites.
- NPCs get their own table, because the 377 cache numbers NPC head icons within `headicons_prayer`.
- Drawing now skips any sprite that's missing.
- A second head icon (for example a skull with a prayer) used to be drawn 25 px lower, over the
  health bar. Icons now stack upwards.

### Cache size limit

- The largest cache file the client reads from disk went from 500,000 to 2,000,000 bytes. The 377
  config archive is 534,000 bytes, so it was rejected and downloaded again on every launch.

### Tests

- `CacheDataTest` runs the real overlay drawing code against real 317 and 377 caches. It checks:
  - chat never touches the bar or icons, at 18 camera setups and through every frame of each chat
    effect
  - stacked icons go upwards
  - every message keeps its own effect adjustments
  - the cache size limit fits every file
  - every head icon loads
  - every sound generates and every song parses
- Set the cache location with `-Drs317.cacheDir`. These tests are skipped when no cache is found.

## Phase 7: Retribution, Smite and Redemption icons

- The 317 head-icon byte has no bits for Retribution, Smite and Redemption, so the server sends them
  on bits a player never otherwise shows: 6, 1 and 2. Players now draw head icons from their own
  table, which maps those bits to `headicons_prayer` sprites 3, 4 and 5 on a 377 cache.
- Hint arrows and the multi-combat icon keep using the shared slots 1, 2 and 7.
- On a 317 cache the player table is the same as the shared one.

## Phase 8: Chat, hotkeys and maintenance

### Press Enter to Chat

- Public chat ignores typing until Enter is pressed. Until then the chat input line reads
  "Press Enter to Chat...".
- Sending a message, pressing Enter on an empty line, or pressing Esc ends typing. Esc keeps any
  unsent text, which comes back the next time you press Enter.
- Prompts that take typed input (amounts, names, private messages, reporting abuse) work exactly
  as before.

### Tab hotkeys

- While not typing in chat, these keys open sidebar tabs, exactly as clicking the tab would:

  | Key | Tab |
  |---|---|
  | 1 | Combat |
  | 2 | Inventory |
  | 3 | Prayer |
  | 4 | Spellbook |
  | 5 | Worn equipment |
  | 6 | Game options |
  | 7 | Player controls |
  | Esc | Logout |

- A tab the server has hidden can't be opened with a hotkey either. Hotkeys also work while a
  dialogue is open in the chatbox.
- `GameShell` now passes Esc through as key value 27, its ASCII code. None of the text inputs
  accept it, so it only reaches the hotkeys.
- What the combat and equipment tabs show (such as the special attack bar or equipment bonuses)
  depends on the interfaces the server sends.

### Faster scaling

- When the window was bigger than 765×503, showing each frame took 19–31 ms, which is longer than
  the 20 ms the game loop allows per frame. The frame is now copied to video memory and scaled on
  the GPU, which takes about 1–2 ms.
- At 1× the picture is unchanged, pixel for pixel. When scaled it is still smoothed (bilinear), and
  on high-DPI screens it comes out slightly crisper than before.

### Cleanup

- `OnDemand.validate()` had a version and CRC check that could never run, because of an early
  `return`. Behavior is unchanged: any file that is present is trusted. The check now sits behind a
  `VERIFY_FILES` switch, off by default, which turns cache verification on if set to `true`.
- Sound effects are no longer copied twice when played at full volume.
- The cache-data tests open each cache file once, instead of leaking a file handle on every read.
