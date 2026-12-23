# oldscape client mod

This is an old-school RuneScape revision 317 client, based on
[Moparisthebest's release](https://www.moparisthebest.com/downloads/rs317.rar), and given a fresh
coat of paint. The goal is to keep it feeling like the client you remember while fixing the bits
that never worked properly, and bringing the code up to date so it runs nicely on modern Java.

It speaks the 317 protocol and runs on either a 317 or a 377 cache.

## What's different

- **Modern Java:** builds and runs on Java 25, with a Maven wrapper so you don't need Maven installed.
- **HD mode:** your graphics card draws the world: sharp at any window size, smooth edges, and movement as smooth as your screen can show. It's on by default. Type `::ld` for the classic look and `::hd` to go back. It's the same game either way.
- **Scroll wheel zoom:** scroll over the game view to move the camera closer or further away.
- **Resizable window:** drag it to any size or go fullscreen. The game scales to fit and stays sharp at 2×, 3× and so on.
- **Sound actually works:** sound effects and music now play (before, they were only ever saved to disk).
- **Readable overheads:** chat no longer gets drawn on top of health bars or head icons in combat, and stacked head icons no longer overlap the health bar.
- **377 cache head icons:** skulls, prayers, hint arrows and the multi-combat icon all show up (and no longer crash the client).
- **All six overhead prayers:** Retribution, Smite and Redemption show above players too.
- **Press Enter to log in:** no need to reach for the login button after typing your password.
- **Press Enter to Chat:** keys don't go into the chatbox until you press Enter.
- **Tab hotkeys:** 1 combat, 2 inventory, 3 prayer, 4 spellbook, 5 equipment, 6 options, 7 player controls, Esc for the logout tab.
- **More 2D drawing tools:** gradients, glows, shadows, rounded corners and smooth lines, ready for building custom interfaces.
- **Harder to break:** odd data from the server, a lost connection or a full pile of loot no longer take the whole client down with them. If it does crash, it tells you and keeps a log.
- **Play over the network:** `-Dclient.server=` connects to a server on another computer.
- **Lots of fixes under the hood:** fewer hangs, a working reconnect, a login you can cancel, smoother rendering, and a window that doesn't freeze when you close it.

See the [changelog](docs/CHANGELOG.md) for the full details.

## Building

You need JDK 25 or newer.

```sh
./mvnw package
```

That builds `target/317-1.0-SNAPSHOT.jar` (with its libraries in `target/lib/`) and runs the tests.

## Running

```sh
java -jar target/317-1.0-SNAPSHOT.jar
```

With no arguments it uses the defaults (node 0, port offset 0, high memory, members, store 32). You
can also spell them out:

```sh
java -jar target/317-1.0-SNAPSHOT.jar <node-id> <port-offset> <lowmem|highmem> <free|members> <storeid>
```

The client connects to a server on your own computer. To play on another one, add
`-Dclient.server=<name or address>` before `-jar`.

The cache is kept in `~/.file_store_<storeid>/`. If something goes wrong, look at `client.0.log` in the same
folder.

To open the window zoomed in, add `-Dclient.scale=2` (or 3, and so on) before `-jar`. If that's
bigger than your screen, it opens as big as fits.

### From an IDE

Run the `Game` class. HD mode needs a few extra Java options, which the jar brings along but an IDE
doesn't know about. If they're missing, the client starts Java again with them by itself. That's
skipped while debugging, so your breakpoints keep working. For VS Code the options are already in
`.vscode/launch.json`. In another IDE, copy them from there if you want to debug HD mode.

### HD mode

The game starts in HD mode. Type `::ld` in chat to turn it off and `::hd` to turn it back on, or add
`-Dclient.hd=false` before `-jar` to start without it. It needs OpenGL 3.3, which all but very old
computers have. The native code for macOS, Linux (x64 and ARM64) and Windows (x64) is included, and the
right one is picked for you. If HD mode can't start, the game carries on without it, and typing `::hd`
tells you so.

So far HD mode has only been run on a Mac, not on Linux or Windows.

## Tests

`./mvnw package` runs the unit tests. A second set of tests checks the client against real cache
data, including that HD mode plays exactly like normal mode: point `-Drs317.cacheDir` at a folder
containing `317/` and/or `377/` cache folders. By default it looks
in `../apollo/data/fs`, and those tests are skipped if there's no cache there.
