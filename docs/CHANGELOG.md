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
  including its seeding. That pads a short seed differently from classic 317 ISAAC, which makes no
  difference to a server, because the client always passes a full one.
- `LruCache` replaces `LRUMap`.
- The window is created on the Swing event thread, and every thread now has a name.
- Network and file streams are closed on every path, using try-with-resources.
- Switch statements were converted to arrow form (checked against the compiled bytecode), along with
  switch expressions and `instanceof` patterns.
- Removed the dead `initApplet` and all but one of the decompiler banners.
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
  the player connected but frozen. It no longer does. (It closed the JAGGRAB socket instead, and left
  the lost connection open. Phase 10 closes the right one.)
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

## Phase 9: HD mode, camera zoom and 2D drawing

### HD mode

- The graphics card draws the game world (OpenGL, through JOGL). This is the default. Typing `::ld`
  goes back to normal mode and `::hd` turns HD mode on again. The client handles both commands itself
  and never sends them to the server. `-Dclient.hd=false` starts it in normal mode.
- The original engine still decides what is visible and in which order it's drawn. In HD mode it
  hands its triangles to the graphics card instead of filling them itself, so colours, draw order and
  draw distance stay the same. They're drawn at the window's own resolution with smoothed edges
  (4× multisampling), instead of at 512×334 and then scaled up.
- Interfaces, text, sprites, the minimap and the models inside interfaces are still drawn by the
  original code, and laid over the 3D picture.
- The game still runs at 50 ticks a second. HD mode draws a frame for every refresh of the screen and
  shows the camera, players, NPCs and projectiles on their way between two ticks.
- Only the picture changes. A test plays the same clicks, typing and camera turns in both modes and
  compares the client's state, its menus and every byte it sends.
- It needs OpenGL 3.3. The build includes JOGL's native code for macOS (Apple silicon and Intel),
  Linux (x64 and ARM64) and Windows (x64), and JOGL picks the one that matches the computer. If HD
  mode can't start, the game carries on in normal mode. Typing `::hd` then says so in the chatbox.
- JOGL needs access to a few internal parts of Java, which only the jar's manifest asked for. Started
  from an IDE, JOGL printed `Caught AppContextInfo(Bug 1004) InaccessibleObjectException`. `Relaunch`
  now checks for the access and, if it's missing, starts Java again with it. While debugging it doesn't,
  so `.vscode/launch.json` sets the same options for VS Code's Run and Debug buttons.
- `HdScene` records a frame, `HdRenderer` draws it, `HdCanvas` shows it in the window, `FrameClock`
  keeps the pace, and `Between` works out the positions between ticks.

### Camera zoom

- Turning the mouse wheel over the 3D view zooms: up to 9 clicks closer (0.42× the original distance)
  and 5 clicks further away (1.61×). The camera glides there.
- The wheel does nothing while an interface covers the view, a menu is open or a cutscene is playing.
- The original decided which tiles are in view with a table made for its own fixed distances. `Scene`
  now works it out exactly, for any distance. In normal mode this also draws some things at the edges
  of the view that the original left out. Nothing it drew is missing.

### Logging in

- Enter in the password field logs in, like the login button. Enter in the username field moves on to
  the password.
- Keys pressed while the login is under way are forgotten, so pressing Enter twice logs in once.

### 2D drawing

- `Draw2D` can draw gradients (down, across, between four corners, and round, each with its own
  transparency at both ends), light that adds to what's behind it, glows, soft shadows, rounded
  rectangles, circles and smooth lines. Clipping areas can be nested.
- `Image24` can draw a sprite scaled or tinted, and make greyscale and outlined copies.
- A filled rectangle in an interface can fade to a second colour: set `IfType.gradientColor`. The
  cache has no field for it, so none of the existing interfaces use it.
- `PreviewDraw2D`, among the tests, shows all of it in a window.

### Fixes

- A key pressed at the same moment as the game was reading the last one could get lost, which showed
  when typing fast.
- `Draw2D.resetBounds()` left the middle of the drawing area where it was. `slide:` chat uses it.
- A few interface colours in the cache have a digit too many. Only the colour itself is read now.

### Tests

- Tests cover the drawing methods, the zoom, the login form, the keyboard queue, the commands, the pace
  of HD mode and what it records.
- `HdPictureTest` draws real places with both renderers and compares the pictures. It's skipped on a
  computer without OpenGL 3.3.
- `HdNativesTest` checks that the build has the native code for every supported system.
- HD mode has been run on macOS (Apple silicon). It hasn't been run on Linux or Windows yet.

## Phase 10: Fixing what the audit found

An audit went over the whole client, and this phase fixes what it found on the client's side. No packet
changed, and neither did the login's encryption.

### Nothing the server sends closes the client

- Item, NPC, graphic, animation, model, interface, tab and player numbers are checked where they are read.
  The client ignores one it doesn't have and writes a line about it to the log, once. Before, many of them
  were stored and closed the whole client a moment later.
- If the game still fails while updating or drawing, the player is logged out with a message on the title
  screen and can log in again.
- Text is read as ISO-8859-1, the way it is sent, so `£` shows instead of closing the client.
- An interface that is a single button or text can be opened.

### Logging in and lost connections

- Logging in runs on its own thread. The title screen stays alive meanwhile and has a cancel button. If the
  server keeps saying "try again", the client gives up after ten tries.
- The lost connection is closed once the client is back in the game. Every lost connection and every failed
  login used to leave a socket and a thread behind.
- `Connection` is simpler: a queue of packets instead of a ring buffer. Closing it always ends its thread.
- In HD mode the world stays visible behind "Connection lost" and "Loading - please wait".
- The list of ignored names is cleared when another player logs in.

### Loading and the cache

- All five cache files share one lock. Two threads could damage the cache for good during a first start.
- Loading no longer hangs or goes on without its files. It keeps trying until the server is there, says so,
  and stops at once when the window is closed.
- The cache goes into the player's own folder first. One that already exists somewhere else is still used.
  Without a usable folder the client runs without a cache.
- After a quiet spell the next new part of the map took over 6 seconds to download. Now it takes about one.
- Downloads over HTTP work. The address used to be put together wrongly. They also have time limits now, and
  JAGGRAB follows the port offset.
- The client starts with Turkish and Azerbaijani settings.

### The game

- Dropping a very valuable stack, such as 2,500 noted crystal bows, no longer logs out everyone nearby.
- Pointing at hundreds of items on the ground no longer closes the client.
- Water and other blocked ground stays blocked when an object on it or next to it is taken away.
- Players in different clothes no longer now and then look the same.
- Objects with more than eight shapes, such as some roofs, no longer show the wrong piece.
- The steps with model 1772 show. They were too deep for the table that sorts a model's faces.
- See-through parts close to the camera have the right transparency in normal mode too.
- Typing an amount above 2,147,483,647 sends the largest amount instead of 0.
- A busy audio device no longer turns sound off until the next start: the client tries it again after ten
  seconds. A sound that the device can't play is skipped.

### Starting and stopping

- `-Dclient.server=<name or address>` connects to a server on another computer.
- The client writes a log, `client.0.log`, in the cache folder. If it crashes, it shows a message that says
  where the log is, and ends with exit code 1.
- On macOS an HD window no longer shows an old picture after coming out from behind other windows.
- The window is called "oldscape client mod". The messages about web browsers are gone.

### Cleanup

- Names and comments that said something wrong are corrected, among them `MESSAGE_PRIVATE` (was
  `MESSAGE_PUBLIC`), the start and end of forced movements, which way occluders run, walls and wall
  decorations in `CollisionMap`, and which scale is the height.
- Names left over from the decompiler, the last banner, methods that nothing used and explicit garbage
  collections are gone.

### Tests

- 311 tests, up from 190. New ones cover reading packets, logging in, connections, downloading, loading, the
  cache, crashes and blocked ground.
- The build also passes on JDK 27.
