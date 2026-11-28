package pepjebs.mapatlases.utils;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import pepjebs.mapatlases.MapAtlasesMod;

/**
 * Shared definition of the coloured atlas pins. The server stores the colour in the
 * vanilla decoration key, so old {@code waypoint_x_z} keys still resolve to red.
 */
public final class WaypointPins {

    private static final String PREFIX = "waypoint_";

    public enum Color {
        RED("red"),
        BLUE("blue"),
        GREEN("green"),
        YELLOW("yellow"),
        ORANGE("orange"),
        APPLE("apple"),
        AQUA("aqua"),
        PURPLE("purple");

        private final String id;
        private final ResourceLocation texture;
        private final ResourceLocation smallTexture;

        Color(String id) {
            this.id = id;
            this.texture = MapAtlasesMod.res("textures/map_marker/pin_" + id + ".png");
            this.smallTexture = MapAtlasesMod.res("textures/map_marker/pin_" + id + "_small.png");
        }

        public String id() {
            return id;
        }

        public ResourceLocation texture() {
            return texture;
        }

        public ResourceLocation smallTexture() {
            return smallTexture;
        }

        public Component displayName() {
            return Component.translatable("message.map_atlases.pin." + id);
        }
    }

    private static int selected = 0;

    private WaypointPins() {
    }

    public static Color selected() {
        return Color.values()[selected];
    }

    public static int selectedIndex() {
        return selected;
    }

    public static void select(int index) {
        Color[] values = Color.values();
        selected = Math.floorMod(index, values.length);
    }

    public static void next() {
        select(selected + 1);
    }

    public static String key(Color color, int x, int z) {
        return PREFIX + color.id() + "_" + x + "_" + z;
    }

    public static boolean isWaypoint(String key, MapDecoration decoration) {
        return key.startsWith(PREFIX) && decoration.getType() == MapDecoration.Type.TARGET_X;
    }

    public static boolean isWaypoint(String key) {
        return key.startsWith(PREFIX);
    }

    public static Color colorForKey(String key) {
        if (!key.startsWith(PREFIX)) {
            return Color.RED;
        }
        int end = key.indexOf('_', PREFIX.length());
        String id = end < 0 ? key.substring(PREFIX.length()) : key.substring(PREFIX.length(), end);
        for (Color color : Color.values()) {
            if (color.id.equals(id)) {
                return color;
            }
        }
        return Color.RED;
    }
}
