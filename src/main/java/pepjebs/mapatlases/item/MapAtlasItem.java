package pepjebs.mapatlases.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.integration.SupplementariesCompat;
import pepjebs.mapatlases.integration.MineTeamMapShare;
import pepjebs.mapatlases.map_collection.AtlasIndexSavedData;
import pepjebs.mapatlases.lifecycle.MapAtlasesServerEvents;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.map_collection.MapKey;
import pepjebs.mapatlases.networking.C2S2COpenAtlasScreenPacket;
import pepjebs.mapatlases.networking.MapAtlasesNetworking;
import pepjebs.mapatlases.utils.*;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class MapAtlasItem extends Item {

    protected static final String EMPTY_MAPS_NBT = "empty";
    protected static final String LOCKED_NBT = "locked";
    protected static final String SELECTED_NBT = "selected";
    public static final String HEIGHT_NBT = "height";
    public static final String TYPE_NBT = "type";
    public static final String ATLAS_ID_NBT = "atlas_id";
    public static final String INDEX_KEY_NBT = "atlas_index_key";
    public static final String WINDOW_MAPS_NBT = "window_maps";
    public static final String WINDOW_META_NBT = "window_meta";
    public static final String WINDOW_SIG_NBT = "window_sig";
    public static final String WINDOW_DIMENSION_NBT = "window_dimension";
    public static final String WINDOW_SLICE_NBT = "window_slice";

    private static final int CLIENT_COLLECTION_CACHE_SIZE = 32;
    private static final Map<String, IMapCollection> CLIENT_COLLECTIONS =
            new LinkedHashMap<>(CLIENT_COLLECTION_CACHE_SIZE, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, IMapCollection> eldest) {
                    return size() > CLIENT_COLLECTION_CACHE_SIZE;
                }
            };

    public MapAtlasItem(Properties settings) {
        super(settings);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) {
            return;
        }
        ItemStack active = MapAtlasesAccessUtils.getAtlasFromPlayerByConfig(player);
        if (active != stack && !ItemStack.isSameItemSameTags(active, stack)) {
            return;
        }
        MapAtlasesServerEvents.onAtlasTick(player, stack);
    }

    public static void removeMap(ItemStack atlas, int mapId, ServerPlayer player) {
        var data = IMapCollection.get(atlas, player.level());
        if (!data.hasId(mapId)) {
            return;
        }
        MapDataHolder holder = data.getById(mapId);
        if (holder == null) {
            holder = MapDataHolder.findFromId(player.level(), mapId);
        }
        if (holder == null) {
            return;
        }
        boolean removed = data.remove(holder);
        if (removed) {
            ItemStack item = holder.createExistingMapItem();
            if (!player.getInventory().add(item)) {
                player.drop(item, false);
            }
        }
    }


    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag isAdvanced) {
        super.appendHoverText(stack, level, tooltip, isAdvanced);

        if (level != null) {
            IMapCollection maps = getMaps(stack, level);
            int mapSize = maps.getCount();
            int empties = getEmptyMaps(stack);
            if (getMaxMapCount() != -1 && mapSize + empties >= getMaxMapCount()) {
                tooltip.add(Component.translatable("item.map_atlases.atlas.tooltip_full", "", null)
                        .withStyle(ChatFormatting.ITALIC).withStyle(ChatFormatting.GRAY));
            }
            tooltip.add(Component.translatable("item.map_atlases.atlas.tooltip_maps", mapSize).withStyle(ChatFormatting.GRAY));
            if (MapAtlasesConfig.requireEmptyMapsToExpand.get() &&
                    MapAtlasesConfig.enableEmptyMapEntryAndFill.get()) {
                // If there are no maps & no empty maps, the atlas is "inactive", so display how many empty maps
                // they *would* receive if they activated the atlas
                if (mapSize + empties == 0) {
                    empties = MapAtlasesConfig.pityActivationMapCount.get();
                }
                tooltip.add(Component.translatable("item.map_atlases.atlas.tooltip_empty", empties).withStyle(ChatFormatting.GRAY));
            }

            tooltip.add(Component.translatable("filled_map.scale", 1 << maps.getScale()).withStyle(ChatFormatting.GRAY));

            if (isLocked(stack)) {
                tooltip.add(Component.translatable("item.map_atlases.atlas.tooltip_locked").withStyle(ChatFormatting.GRAY));
            }
            Slice selected = getSelectedSlice(stack, level.dimension());
            Integer slice = selected.height();
            if (slice != null) {
                tooltip.add(Component.translatable("item.map_atlases.atlas.tooltip_slice", slice).withStyle(ChatFormatting.GRAY));
            }
            var type = selected.type();
            if (type != MapType.VANILLA) {
                tooltip.add(Component.translatable("item.map_atlases.atlas.tooltip_type", type.getName()).withStyle(ChatFormatting.GRAY));
            }
            if(MapAtlasesMod.SUPPLEMENTARIES && SupplementariesCompat.hasAntiqueInk(stack)){
                tooltip.add(Component.translatable("item.map_atlases.atlas.supplementaries_antique").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        CompoundTag tag = stack.getOrCreateTag();
        convertOldAtlas(level, stack);
        if (player.isSecondaryUseActive()) {
            boolean locked = !tag.getBoolean(LOCKED_NBT);
            tag.putBoolean(LOCKED_NBT, locked);
            if (player.level().isClientSide) {
                player.displayClientMessage(Component.translatable(locked ? "message.map_atlases.locked" : "message.map_atlases.unlocked"), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (player instanceof ServerPlayer sp) {
            syncAndOpenGui(sp, stack, null, true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void convertOldAtlas(Level level, ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        //convert old atlas
        if (tag.contains("maps")) {
            IMapCollection maps = getMaps(stack, level);
            for (var i : tag.getIntArray("maps")) {
                maps.add(i, level);
            }
            tag.remove("maps");
        }
    }

    // convert lectern
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return super.useOn(context);
        }
        BlockPos blockPos = context.getClickedPos();

        Level level = context.getLevel();
        BlockState blockState = level.getBlockState(blockPos);
        ItemStack stack = context.getItemInHand();
        if (blockState.is(Blocks.LECTERN)) {
            if (level.getBlockEntity(blockPos) instanceof AtlasLectern ah) {
                ah.mapatlases$setAtlas(player, stack);
                //height.sendBlockUpdated(blockPos, blockState, blockState, 3);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (blockState.is(BlockTags.BANNERS)) {
            if (!level.isClientSide) {

                IMapCollection maps = getMaps(stack, level);
                MapDataHolder mapState = maps.select(MapKey.at(maps.getScale(), player, getSelectedSlice(stack, level.dimension())));
                if (mapState == null) return InteractionResult.FAIL;
                boolean didAdd = mapState.data.toggleBanner(level, blockPos);
                if (!didAdd)
                    return InteractionResult.FAIL;
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        } else {
            //others deco

            return super.useOn(context);
        }
    }


    // Utilities functions


    public static void syncAndOpenGui(ServerPlayer player, ItemStack atlas, @Nullable BlockPos lecternPos,
                                      boolean bigMap) {
        if (atlas.isEmpty()) return;
        if (player.level() instanceof ServerLevel serverLevel) {
            MapAtlasItem.updateIndexKey(atlas, serverLevel, player);
        }
        IMapCollection maps = MapAtlasItem.getMaps(atlas, player.level());
        Slice slice = getSelectedSlice(atlas, player.level().dimension());
        maps.refreshWindow(player, slice, true);
       MapAtlasesNetworking.CHANNEL.sendToClientPlayer(player, new C2S2COpenAtlasScreenPacket(lecternPos, bigMap));
    }

    public static void setSelectedSlice(ItemStack stack, Slice slice) {
        MapType t = slice.type();
        Integer h = slice.height();
        var dimension = slice.dimension();
        if (h == null && t == MapType.VANILLA) {
            CompoundTag tag = stack.getTagElement(SELECTED_NBT);
            if (tag != null) {
                tag.remove(dimension.location().toString());
            }

        } else {
            CompoundTag tag = stack.getOrCreateTagElement(SELECTED_NBT);
            tag.put(dimension.location().toString(), slice.save());
        }
    }
    public static IMapCollection getMaps(ItemStack stack, Level level) {
        if (level != null && level.isClientSide && stack.getItem() instanceof MapAtlasItem) {
            UUID atlasId = getAtlasId(stack);
            if (atlasId != null) {
                String key = collectionCacheKey(stack, level, atlasId);
                IMapCollection cached = CLIENT_COLLECTIONS.get(key);
                if (cached != null) {
                    return cached;
                }
                IMapCollection created = IMapCollection.get(stack, level);
                CLIENT_COLLECTIONS.put(key, created);
                return created;
            }
        }
        return IMapCollection.get(stack, level);
    }

    private static String collectionCacheKey(ItemStack stack, Level level, UUID atlasId) {
        CompoundTag tag = stack.getTag();
        long signature = tag == null ? 0L : tag.getLong(WINDOW_SIG_NBT);
        // CompoundTag has no content hashCode. Using it made every server NBT sync
        // produce a new client collection, which forced needless HUD re-initialisation.
        int meta = tag == null ? 0 : tag.getCompound(WINDOW_META_NBT).toString().hashCode();
        int selected = tag == null ? 0 : tag.getCompound(SELECTED_NBT).toString().hashCode();
        int windowSlice = tag == null ? 0 : tag.getCompound(WINDOW_SLICE_NBT).toString().hashCode();
        return atlasId + "|" + getIndexKey(stack) + "|" + level.dimension().location() + "|" + signature
                + "|" + meta + "|" + selected + "|" + windowSlice;
    }

    public static void clearCollectionCache() {
        CLIENT_COLLECTIONS.clear();
    }

    public static int getMaxMapCount() {
        if (MapAtlasesConfig.unlimitedMaps.get()) {
            return -1;
        }
        return MapAtlasesConfig.maxMapCount.get();
    }

    @Nullable
    public static UUID getAtlasId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(ATLAS_ID_NBT)) {
            return null;
        }
        try {
            return UUID.fromString(tag.getString(ATLAS_ID_NBT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static UUID getOrCreateAtlasId(ItemStack stack) {
        UUID id = getAtlasId(stack);
        if (id == null) {
            id = UUID.randomUUID();
            stack.getOrCreateTag().putString(ATLAS_ID_NBT, id.toString());
        }
        return id;
    }

    public static void setAtlasId(ItemStack stack, UUID id) {
        stack.getOrCreateTag().putString(ATLAS_ID_NBT, id.toString());
    }

    @NotNull
    public static String getIndexKey(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(INDEX_KEY_NBT)) {
            return tag.getString(INDEX_KEY_NBT);
        }
        UUID id = getAtlasId(stack);
        return id == null ? "" : id.toString();
    }

    /**
     * Updates the shared/private index key and copies metadata to the new index
     * when a player joins/leaves a MineTeam team.
     */
    public static void updateIndexKey(ItemStack stack, ServerLevel level, Player player) {
        UUID id = getOrCreateAtlasId(stack);
        IMapCollection currentMaps = getMaps(stack, level);
        Integer scale = currentMaps.getCount() > 0 ? (int) currentMaps.getScale() : null;
        String newKey = MineTeamMapShare.indexKey(player, id, scale);
        String oldKey = getIndexKey(stack);
        if (oldKey.isEmpty()) {
            oldKey = id.toString();
        }
        if (newKey.equals(oldKey)) {
            return;
        }
        AtlasIndexSavedData data = AtlasIndexSavedData.get(level);
        AtlasIndexSavedData.AtlasIndex oldIndex = data.get(oldKey);
        AtlasIndexSavedData.AtlasIndex newIndex = data.getOrCreate(newKey);
        String oldTeam = teamBase(oldKey);
        String newTeam = teamBase(newKey);
        boolean switchingTeams = oldTeam != null && newTeam != null && !oldTeam.equals(newTeam);
        if (oldIndex != null && !switchingTeams) {
            for (AtlasIndexSavedData.Entry entry : oldIndex.allEntries()) {
                pepjebs.mapatlases.utils.Slice slice = oldIndex.sliceOf(entry.mapId());
                if (slice != null) {
                    if (!newIndex.add(slice, entry.scale(), entry.centerX(), entry.centerZ(), entry.mapId())) {
                        MapAtlasesMod.LOGGER.warn("Failed to merge atlas map {} into index {}", entry.mapId(), newKey);
                    }
                }
            }
        }
        data.setDirty();
        stack.getOrCreateTag().putString(INDEX_KEY_NBT, newKey);
    }

    @Nullable
    private static String teamBase(String key) {
        if (!key.startsWith("team:")) {
            return null;
        }
        int split = key.lastIndexOf(':');
        return split <= "team:".length() ? key : key.substring(0, split);
    }

    public static int[] getWindowIds(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? new int[0] : tag.getIntArray(WINDOW_MAPS_NBT);
    }

    public static void writeWindow(ItemStack stack, int[] ids, long signature, CompoundTag meta,
                                   net.minecraft.resources.ResourceKey<Level> dimension,
                                   pepjebs.mapatlases.utils.Slice slice) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putIntArray(WINDOW_MAPS_NBT, ids);
        tag.putLong(WINDOW_SIG_NBT, signature);
        tag.put(WINDOW_META_NBT, meta);
        tag.putString(WINDOW_DIMENSION_NBT, dimension.location().toString());
        tag.put(WINDOW_SLICE_NBT, slice.save());
    }

    public static int getEmptyMaps(ItemStack atlas) {
        CompoundTag tag = atlas.getTag();
        return tag != null && tag.contains(EMPTY_MAPS_NBT) ? tag.getInt(EMPTY_MAPS_NBT) : 0;
    }

    public static void setEmptyMaps(ItemStack stack, int count) {
        stack.getOrCreateTag().putInt(EMPTY_MAPS_NBT, count);
    }

    public static void increaseEmptyMaps(ItemStack stack, int count) {
        setEmptyMaps(stack, getEmptyMaps(stack) + count);
    }

    public static boolean isLocked(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(LOCKED_NBT);
    }

    @NotNull
    public static Slice getSelectedSlice(ItemStack stack, ResourceKey<Level> dimension) {
        CompoundTag tag = stack.getTagElement(SELECTED_NBT);
        if (tag != null) {
            String string = dimension.location().toString();
            if (tag.contains(string)) {
                var t = tag.getCompound(string);
                return Slice.parse(t, dimension);
            }
        }
        return Slice.of(MapType.VANILLA, null, dimension);
    }

    @Override
    public void onCraftedBy(ItemStack stack, Level level, Player pPlayer) {
        super.onCraftedBy(stack, level, pPlayer);

        validateSelectedSlices(stack, level);
        convertOldAtlas(level, stack);
    }

    private static void validateSelectedSlices(ItemStack pStack, Level level) {
        var maps = getMaps(pStack, level);
        for (var dimension : maps.getAvailableDimensions()) {
            Slice selected = getSelectedSlice(pStack, dimension);
            var types = maps.getAvailableTypes(dimension);
            if (types.isEmpty()) {
                continue;
            }
            MapType type = types.contains(selected.type()) ? selected.type() : types.iterator().next();
            var heights = maps.getHeightTree(dimension, type);
            if (heights.isEmpty()) {
                continue;
            }
            if (!types.contains(selected.type()) || !heights.contains(selected.heightOrTop())) {
                setSelectedSlice(pStack, Slice.of(type, heights.first(), dimension));
            }
        }
    }

}
