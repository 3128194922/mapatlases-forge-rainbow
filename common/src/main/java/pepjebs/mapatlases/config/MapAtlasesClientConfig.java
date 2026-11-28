package pepjebs.mapatlases.config;

import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.client.Anchoring;
import pepjebs.mapatlases.client.InHandMode;

import java.util.function.Supplier;

public class MapAtlasesClientConfig {


    static {
        ConfigBuilder builder = ConfigBuilder.create(MapAtlasesMod.MOD_ID, ConfigType.CLIENT);


        builder.push("minimap");
        hideWhenInventoryOpen = builder
                .comment("Hides minimap when inventory is open")
                .define("hide_when_inventory_is_open", false);
        showsMapBackground = builder
                .comment("Shows a background texture for each map, useful to see where each map ends")
                .define("shows_map_background", false);

        hideWhenInHand = builder.comment("Hide minimap when holding the atlas in hand")
                .define("hide_when_in_hand", true);
        yOnlyWithSlice = builder.comment("Only display y coordinates if atlas holds some slice maps")
                .define("only_show_y_when_has_slices", true);

        miniMapScale = builder
                .comment("Multiplier for the auto minimap size. Base size is 25% of the screen height (square)")
                .define("scale", 1f, 0.1f, 4f);
        drawMiniMapHUD = builder
                .comment("If 'true', the Mini-Map of the Active Map will be drawn on the HUD while the Atlas is active.")
                .define("enabled", true);

        miniMapZoomMultiplier = builder.comment("How many maps to display in a single minimap. Essentially zoom. Can be a fraction")
                .define("zoom_multiplier", 1, 0.001, 100);

        miniMapAnchoring = builder
                .comment("Controls anchor corner of the mini-map: UPPER_LEFT, UPPER_RIGHT, LOWER_LEFT, LOWER_RIGHT")
                .define("anchoring", Anchoring.UPPER_RIGHT);

        miniMapHorizontalOffset = builder
                .comment("An integer which will offset the mini-map horizontally")
                .define("horizontal_offset", 0, -4000, 4000);

        miniMapVerticalOffset = builder
                .comment("An integer which will offset the mini-map vertically")
                .define("vertical_offset", 0, -4000, 4000);

        activePotionVerticalOffset = builder
                .comment("The number of pixels to shift vertically when there's an active effect")
                .define("active_potion_effects_vertical_offset", 26, -4000, 4000);

        drawMinimapCoords = builder
                .comment("When enabled, the player's current Coords will be displayed")
                .define("coordinate_text", true);
        drawMinimapChunkCoords = builder
                .comment("Displays chunk coordinates")
                .define("chunk_coordinate_text", false);

        drawMinimapBiome = builder
                .comment("When enabled, the player's current Biome will be displayed under the mini-map")
                .define("biome_text", false);

        minimapCoordsAndBiomeScale = builder
                .comment("Sets the scale of the text rendered for Coords and Biome mini-map data")
                .define("coords_and_biome_scale", 1, 0, 10d);

        miniMapDecorationScale = builder
                .comment("Sets the scale of the map icons rendered in the mini-map (waypoints, banners, item frames)")
                .define("decoration_scale", 0.5d, 0, 10d);

        miniMapDecorationTextScale = builder.comment("Scale multiplier for Map Markers text on the mini-map")
                .define("map_markers_text_scale", 1, 0, 10f);

        miniMapFollowPlayer = builder.comment("Allows minimap to follow player movement instead of only displaying current map")
                .define("follow_player", true);

        miniMapRotate = builder.comment("When enabled the map rotates with the player; when disabled the map stays north-up (fixed 上北下南)")
                .define("rotate_with_player", false);
        drawMinimapCardinals = builder.comment("Draw cardinal directions on minimap")
                .define("cardinal_directions", true);
        miniMapCardinalsScale = builder.comment("Scale of cardinal directions on minimap")
                        .define("cardinal_scale", 1f, 0, 2);
        miniMapOnlyNorth = builder.comment("Only shows north cardinal direction")
                        .define("only_show_north_cardinal", false);
        miniMapBorder = builder.comment("Shows map separation borders")
                        .define("map_borders", true);

        minimapSkyLight = builder.comment("Use sky color for minimap")
                        .define("darken_at_night", false);

        mapChangeSound = builder.comment("Plays page turn sound when current active map changes. Works best when paired with no rotation and no player follow")
                        .define("map_change_sound", false);

        mapTextureCacheSize = builder.comment(
                        "Maximum number of map textures kept in the client cache while no atlas screen is open. "
                                + "Older textures are released to prevent memory growth when the atlas contains many maps. "
                                + "0 disables trimming.")
                .define("map_texture_cache_size", 64, 0, 4096);

        automaticSlice = builder.comment("Automatically switches to the nearest slice when possible")
                        .define("automatic_slice_change", false);
        builder.pop();

        builder.push("world_map");

        worldMapCrossair = builder.define("crossair", false);
        worldMapBigTexture = builder
                .comment("Use bigger book like texture for worldmap view. Makes the view a bit bigger." +
                        " Recommended to ebe used with map scale 1 (you might want to lower lectern one too if buttons dont show)")
                .define("alternative_texture", false);
        worldMapSmoothPanning = builder.comment("Pan smoothly. When off it will pan in map increments instead")
                .define("smooth_panning", true);
        worldMapSmoothZooming = builder.comment("Makes zooming work smoothly instead of in 2 maps increments")
                .define("smooth_zooming", true);
        worldMapZoomScrollSpeed = builder.define("zoom_scroll_speed", 1d, 0, 10);

        worldMapScale = builder
                .comment("Global scale of the entire world map GUI (book texture included). 1 = pixel perfect")
                .define("scale", 2.5f, 0, 20);
        lecternWorldMapScale = builder
                .comment("Global scale of the entire world map GUI when opening from lectern (book texture included)")
                .define("lectern_scale", 2f, 0, 20);

        worldMapBorder = builder.comment("Shows map separation borders")
                .define("map_borders", true);
        drawWorldMapCoords = builder
                .comment("When enabled, the Atlas world map coordinates will be displayed")
                .define("draw_coordinates", true);
        drawPinMapCoords = builder
                .comment("When enabled, the Atlas world map pins will have their coordinates displayed when hovered")
                .define("draw_coordinates_pin", true);
        worldMapCoordsScale = builder
                .comment("Sets the scale of the text rendered for Coords world-map data")
                .define("coordinates_scale", 1, 0, 10d);

        worldMapDecorationScale = builder
                .comment("Sets the scale of the map icons rendered in the world-map")
                .define("decoration_scale", 1, 0, 10d);

        worldMapDecorationTextScale = builder.comment("Scale multiplier for Map Markers text on the world-map")
                .define("map_markers_text_scale", 1, 0, 10f);

        worldMapCompactSliceIndicator = builder
                .comment("Rearranges the position of the slice indicator to be more compact. You will need supplementaries slice maps to use this")
                .define("compact_slices_indicator", false);

        worldMapFollowPlayer = builder.comment("Allows minimap to follow player movement instead of only displaying current map")
                .define("follow_player", true);
        worldMapMode = builder
                .comment("World map interface: BOOK (book-style) or FULLSCREEN (fullscreen Big Map)")
                .define("mode", WorldMapMode.BOOK);
        builder.pop();

        builder.push("big_map");
        bigMapWaypoints = builder
                .comment("Allow left-click to add a coloured pin and right-click to remove it in the big map/book view")
                .define("waypoints", true);
        entityDots = builder
                .comment("Show nearby living entities with boss/hostile/neutral/passive map_marker icons")
                .define("entity_dots", true);
        entityDotsRadius = builder
                .comment("Radius in blocks used to collect entities for the dots")
                .define("entity_dots_radius", 64, 8, 256);
        entityDotsOnMinimap = builder
                .comment("Also draw the entity dots on the minimap HUD")
                .define("entity_dots_on_minimap", true);
        builder.pop();

        builder.push("misc");

        soundScalar = builder
                .comment("Multiplier for all the Atlases sound float")
                .define("soundScalar", 1, 0, 10d);

        inHandMode = builder.comment("Render atlas like normal map when in hand")
                .define("in_hand_renderer", InHandMode.NOT_LOCKED);

        builder.pop();

        builder.push("supplementaries_integration");
        nightLightMap = builder.comment("Recolors map texture at night to make them use night lightmap. Requires light_map config in common configs")
                .define("night_lightmap", true);

        builder.pop();

        SPEC = builder.buildAndRegister();
    }

    public static final Supplier<Boolean> drawMiniMapHUD;
    public static final Supplier<Double> miniMapZoomMultiplier;
    public static final Supplier<Anchoring> miniMapAnchoring;
    public static final Supplier<Integer> miniMapHorizontalOffset;
    public static final Supplier<Integer> miniMapVerticalOffset;
    public static final Supplier<Integer> activePotionVerticalOffset;
    public static final Supplier<Boolean> drawMinimapCoords;
    public static final Supplier<Boolean> drawMinimapChunkCoords;
    public static final Supplier<Boolean> drawMinimapBiome;
    public static final Supplier<Boolean> drawWorldMapCoords;
    public static final Supplier<Boolean> drawPinMapCoords;
    public static final Supplier<Boolean> drawMinimapCardinals;
    public static final Supplier<Boolean> miniMapOnlyNorth;
    public static final Supplier<Boolean> miniMapBorder;
    public static final Supplier<Boolean> minimapSkyLight;
    public static final Supplier<Boolean> mapChangeSound;
    public static final Supplier<Integer> mapTextureCacheSize;
    public static final Supplier<Boolean> automaticSlice;
    public static final Supplier<Boolean> worldMapBorder;
    public static final Supplier<Double> miniMapCardinalsScale;
    public static final Supplier<Double> minimapCoordsAndBiomeScale;
    public static final Supplier<Double> worldMapCoordsScale;
    public static final Supplier<Double> miniMapDecorationScale;
    public static final Supplier<Double> miniMapDecorationTextScale;
    public static final Supplier<Double> worldMapDecorationScale;
    public static final Supplier<Double> worldMapDecorationTextScale;
    public static final Supplier<Double> soundScalar;
    public static final Supplier<Boolean> worldMapCompactSliceIndicator;
    public static final Supplier<Boolean> miniMapRotate;
    public static final Supplier<Boolean> miniMapFollowPlayer;
    public static final Supplier<Boolean> worldMapFollowPlayer;
    public static final Supplier<WorldMapMode> worldMapMode;
    public static final Supplier<Boolean> bigMapWaypoints;
    public static final Supplier<Boolean> entityDots;
    public static final Supplier<Integer> entityDotsRadius;
    public static final Supplier<Boolean> entityDotsOnMinimap;
    public static final Supplier<Boolean> yOnlyWithSlice;
    public static final Supplier<Boolean> worldMapSmoothPanning;
    public static final Supplier<Boolean> worldMapSmoothZooming;
    public static final Supplier<Double> worldMapZoomScrollSpeed;
    public static final Supplier<Boolean> worldMapBigTexture;
    public static final Supplier<Boolean> worldMapCrossair;
    public static final Supplier<Boolean> hideWhenInHand;
    public static final Supplier<InHandMode> inHandMode;
    public static final Supplier<Double> miniMapScale;
    public static final Supplier<Double> worldMapScale;
    public static final Supplier<Double> lecternWorldMapScale;
    public static final Supplier<Boolean> nightLightMap;
    public static final Supplier<Boolean> showsMapBackground;
    public static final Supplier<Boolean> hideWhenInventoryOpen;

    public static final ConfigSpec SPEC;


    public static void init() {
    }
}
