import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Everything a {@link Game} knows, by name, to see what a piece of code changes. Follows the fields of
 * all of the client's own objects that the game can reach.
 */
final class GameState {

    /**
     * What is not looked into: the map, everything that comes from the cache, and pictures.
     */
    private static final Set<Class<?>> SKIPPED = Set.of(
        Scene.class, CollisionMap.class, OnDemand.class, FileArchive.class, FileStore.class, AudioPlayer.class,
        NPCType.class, SeqType.class, SpotAnimType.class, BitmapFont.class, Image24.class, Image8.class,
        DrawArea.class, HdScene.class, HdFrame.class);

    private GameState() {
    }

    static Map<String, Object> of(Game game) throws IllegalAccessException {
        Map<String, Object> state = new TreeMap<>();
        IdentityHashMap<Object, String> seen = new IdentityHashMap<>();
        Deque<Object> toVisit = new ArrayDeque<>();
        seen.put(game, "game");
        toVisit.add(game);

        state.put("Game.loopCycle", Game.loopCycle);
        state.put("Scene.takingInput", Scene.takingInput);
        state.put("Scene.clickTileX", Scene.clickTileX);
        state.put("Scene.clickTileZ", Scene.clickTileZ);

        while (!toVisit.isEmpty()) {
            Object object = toVisit.remove();
            String path = seen.get(object);
            if (object instanceof Object[] array) {
                for (int i = 0; i < array.length; i++) {
                    if (array[i] != null) {
                        add(state, path + "[" + i + "]", array[i], seen, toVisit);
                    }
                }
                continue;
            }
            for (Class<?> type = object.getClass(); isOurs(type); type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())) {
                        field.setAccessible(true);
                        add(state, path + "." + field.getName(), field.get(object), seen, toVisit);
                    }
                }
            }
        }
        return state;
    }

    private static void add(Map<String, Object> state, String path, Object value, IdentityHashMap<Object, String> seen, Deque<Object> toVisit) {
        if (value == null) {
            state.put(path, "null");
        } else if ((value instanceof Number) || (value instanceof Boolean) || (value instanceof Character) || (value instanceof String) || (value instanceof Enum)) {
            state.put(path, value);
        } else if (value.getClass().isArray() && value.getClass().getComponentType().isPrimitive()) {
            state.put(path, contents(value));
        } else if (!SKIPPED.contains(value.getClass()) && !(value instanceof HdDisplay) && (isOurs(value.getClass()) || (value instanceof Object[]))) {
            String known = seen.putIfAbsent(value, path);
            if (known == null) {
                toVisit.add(value);
            }
            state.put(path, "-> " + ((known == null) ? path : known));
        }
    }

    private static Object contents(Object array) {
        int length = Array.getLength(array);
        Object[] boxed = new Object[Math.min(length, 32)];
        for (int i = 0; i < boxed.length; i++) {
            boxed[i] = Array.get(array, i);
        }
        int hash = switch (array) {
            case int[] a -> Arrays.hashCode(a);
            case byte[] a -> Arrays.hashCode(a);
            case boolean[] a -> Arrays.hashCode(a);
            case long[] a -> Arrays.hashCode(a);
            case float[] a -> Arrays.hashCode(a);
            case double[] a -> Arrays.hashCode(a);
            case short[] a -> Arrays.hashCode(a);
            case char[] a -> Arrays.hashCode(a);
            default -> throw new IllegalArgumentException(array.getClass().toString());
        };
        return Arrays.toString(boxed) + ((length > boxed.length) ? ("... of " + length + ", hash " + hash) : "");
    }

    private static boolean isOurs(Class<?> type) {
        return (type != null) && !type.isArray() && type.getPackageName().isEmpty();
    }

    /**
     * What differs between two states, one line each.
     */
    static List<String> differences(Map<String, Object> before, Map<String, Object> after) {
        Set<String> names = new TreeSet<>(before.keySet());
        names.addAll(after.keySet());
        return names.stream()
            .filter(name -> !Objects.equals(before.get(name), after.get(name)))
            .map(name -> name + ": " + before.get(name) + " -> " + after.get(name))
            .toList();
    }

}
