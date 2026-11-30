package pepjebs.mapatlases.utils;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.MapAtlasesMod;

/**
 * Shared definition of the coloured atlas pins. The server stores the colour in the
 * vanilla decoration key, so old {@code waypoint_x_z} keys still resolve to red.
 *
 * <p>Vanilla map packets drop decoration keys on the client and only keep the icon,
 * position, rotation and name. The colour is therefore mirrored into the decoration
 * name: default pins use the translatable {@code message.map_atlases.pin.<id>} key and
 * custom names carry the colour as their text colour.</p>
 */
public final class WaypointPins {

    private static final String PREFIX = "waypoint_";
    private static final String NAME_PREFIX = "message.map_atlases.pin.";

    public enum Color {
        RED("red", 0xE03A3A),
        BLUE("blue", 0x3B6FE0),
        GREEN("green", 0x3FB84A),
        YELLOW("yellow", 0xE8D44D),
        ORANGE("orange", 0xE8873A),
        APPLE("apple", 0x9BCB3F),
        AQUA("aqua", 0x3FD0D0),
        PURPLE("purple", 0x9B4FE0);

        private final String id;
        private final int rgb;
        private final ResourceLocation texture;
        private final ResourceLocation smallTexture;

        Color(String id, int rgb) {
            this.id = id;
            this.rgb = rgb;
            this.texture = MapAtlasesMod.res("textures/map_marker/pin_" + id + ".png");
            this.smallTexture = MapAtlasesMod.res("textures/map_marker/pin_" + id + "_small.png");
        }

        public String id() {
            return id;
        }

        public int rgb() {
            return rgb;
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

    /**
     * Builds the decoration name the client uses both as a label and as the colour source.
     */
    public static Component displayName(Color color, String customName) {
        String trimmed = customName == null ? "" : customName.trim();
        if (trimmed.isEmpty()) {
            return Component.translatable(NAME_PREFIX + color.id());
        }
        return Component.literal(trimmed).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(color.rgb())));
    }

    public static boolean isWaypoint(String key, MapDecoration decoration) {
        if (decoration.getType() != MapDecoration.Type.TARGET_X) {
            return false;
        }
        return key.startsWith(PREFIX) || colorForMarker(decoration) != null;
    }

    public static boolean isWaypoint(String key) {
        return key.startsWith(PREFIX);
    }

    /**
     * Resolves the colour from a decoration received over the network. Default pins use
     * their translatable name; named pins carry the palette colour in the text style.
     * Literal names without a style come from atlases created before the colour was
     * embedded, so they still count as pins and fall back to red.
     */
    @Nullable
    public static Color colorForMarker(MapDecoration decoration) {
        Component name = decoration.getName();
        if (name == null) {
            return null;
        }
        if (name.getContents() instanceof TranslatableContents translatable
                && translatable.getKey().startsWith(NAME_PREFIX)) {
            return byId(translatable.getKey().substring(NAME_PREFIX.length()));
        }
        TextColor textColor = name.getStyle().getColor();
        if (textColor != null) {
            return nearest(textColor.getValue());
        }
        if (!(name.getContents() instanceof TranslatableContents) && !name.getString().isBlank()) {
            return Color.RED;
        }
        return null;
    }

    public static Color colorForDecoration(String key, MapDecoration decoration) {
        if (key.startsWith(PREFIX)) {
            return colorForKey(key);
        }
        Color color = colorForMarker(decoration);
        return color == null ? Color.RED : color;
    }

    /**
     * Ensures an existing server-side pin name carries its colour so the client can
     * resolve it after the vanilla packet strips the decoration key.
     */
    public static Component withColor(Component name, Color color) {
        TextColor textColor = TextColor.fromRgb(color.rgb());
        if (name.getContents() instanceof TranslatableContents translatable
                && translatable.getKey().startsWith(NAME_PREFIX)) {
            return Component.translatable(NAME_PREFIX + color.id());
        }
        return name.copy().withStyle(name.getStyle().withColor(textColor));
    }

    public static Color colorForKey(String key) {
        if (!key.startsWith(PREFIX)) {
            return Color.RED;
        }
        int end = key.indexOf('_', PREFIX.length());
        String id = end < 0 ? key.substring(PREFIX.length()) : key.substring(PREFIX.length(), end);
        Color color = byId(id);
        return color == null ? Color.RED : color;
    }

    @Nullable
    private static Color byId(String id) {
        for (Color color : Color.values()) {
            if (color.id.equals(id)) {
                return color;
            }
        }
        return null;
    }

    private static Color nearest(int rgb) {
        int red = (rgb >> 16) & 0xFF;
        int green = (rgb >> 8) & 0xFF;
        int blue = rgb & 0xFF;
        Color best = Color.RED;
        int bestDistance = Integer.MAX_VALUE;
        for (Color color : Color.values()) {
            int dr = red - ((color.rgb >> 16) & 0xFF);
            int dg = green - ((color.rgb >> 8) & 0xFF);
            int db = blue - (color.rgb & 0xFF);
            int distance = dr * dr + dg * dg + db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = color;
            }
        }
        return best;
    }
}
