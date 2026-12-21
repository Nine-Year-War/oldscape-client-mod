import java.io.IOException;

/**
 * Loads the sprites drawn above heads (skulls, prayers, hint arrows) and the multi-combat icon.
 *
 * <p>The client indexes these by 317 slot: player head icon bit {@code n} draws slot {@code n},
 * hint arrows use slots 2 and 7, and the multi-combat indicator slot 1. A 317 cache has them all
 * in one {@code headicons} set. A 377 cache has no such set: it splits them into
 * {@code headicons_pk}, {@code headicons_prayer}, {@code headicons_hint} and
 * {@code overlay_multiway}, so the 317 layout is rebuilt from those. Slots with no 377 equivalent
 * stay {@code null}; callers must skip null sprites.
 *
 * <p>NPC definitions name their head icon by number too, but a 377 cache numbers them within
 * {@code headicons_prayer} (the Kalphite Queen's melee form is icon 3 in 317 and 0 in 377), so NPCs
 * get their own table.
 *
 * <p>Players get their own table as well. The 317 head icon byte has no bits for Retribution,
 * Smite and Redemption, so the server sends them on bits a player never otherwise shows (6, 1 and
 * 2); the player table puts those prayers on slots 6, 1 and 2, while hint arrows and the
 * multi-combat icon keep using the shared slots.
 */
final class HeadIcons {

    /**
     * How many slots the client keeps (the original client's array size).
     */
    static final int SLOTS = 20;

    /**
     * For a 377 cache: 317 slot -> {sprite set, index}. Matched by comparing the sprites.
     */
    private static final Object[][] SLOTS_FROM_377 = {
        {"headicons_pk", 0},       // 0 white skull
        {"overlay_multiway", 0},   // 1 crossed swords (also the multi-combat indicator)
        {"headicons_hint", 0},     // 2 filled arrow (NPC and tile hints)
        {"headicons_prayer", 0},   // 3 protect from melee
        {"headicons_prayer", 1},   // 4 protect from missiles
        {"headicons_prayer", 2},   // 5 protect from magic
        null,                      // 6 not in the 377 cache
        {"headicons_hint", 1},     // 7 hollow arrow (player hints)
        {"headicons_prayer", 6},   // 8 protect from missiles and magic
    };

    /**
     * Sprites in the 377 cache's {@code headicons_prayer} set. Loading past the end of a sprite set
     * does not fail cleanly (it can read garbage sizes and run out of memory), so only known sprites
     * are loaded.
     */
    private static final int PRAYER_ICONS_377 = 7;

    private HeadIcons() {
    }

    static boolean isSplitLayout(FileArchive media) throws IOException {
        return media.read("headicons.dat") == null;
    }

    /**
     * The 317-slot table used for player icons, hint arrows and the multi-combat icon.
     */
    static Image24[] loadSlots(FileArchive media) throws IOException {
        Image24[] icons = new Image24[SLOTS];
        if (!isSplitLayout(media)) {
            // A 317 cache: load until the set runs out, as the client always has.
            try {
                for (int i = 0; i < SLOTS; i++) {
                    icons[i] = new Image24(media, "headicons", i);
                }
            } catch (Exception ignored) {
                // Expected: the loop stops at the first sprite the set does not have.
            }
            return icons;
        }
        for (int slot = 0; slot < SLOTS_FROM_377.length; slot++) {
            Object[] source = SLOTS_FROM_377[slot];
            if (source != null) {
                icons[slot] = load(media, (String) source[0], (Integer) source[1]);
            }
        }
        return icons;
    }

    /**
     * The table player head icon bits draw from: the 317 slots, with the prayers that have no 317
     * slot on bits players never use. This must match the server's encoding of the head icon byte.
     */
    static Image24[] loadPlayerSlots(FileArchive media, Image24[] slots) throws IOException {
        if (!isSplitLayout(media)) {
            return slots;
        }
        Image24[] icons = slots.clone();
        icons[6] = load(media, "headicons_prayer", 3); // Retribution
        icons[1] = load(media, "headicons_prayer", 4); // Smite
        icons[2] = load(media, "headicons_prayer", 5); // Redemption
        return icons;
    }

    /**
     * The table NPC definitions index into.
     */
    static Image24[] loadNpcIcons(FileArchive media, Image24[] slots) throws IOException {
        if (!isSplitLayout(media)) {
            return slots;
        }
        Image24[] icons = new Image24[SLOTS];
        for (int i = 0; i < PRAYER_ICONS_377; i++) {
            icons[i] = load(media, "headicons_prayer", i);
        }
        return icons;
    }

    private static Image24 load(FileArchive media, String set, int index) throws IOException {
        if (media.read(set + ".dat") == null) {
            return null;
        }
        try {
            return new Image24(media, set, index);
        } catch (Exception e) {
            Log.warn("Could not load head icon " + set + " " + index, e);
            return null;
        }
    }

}
