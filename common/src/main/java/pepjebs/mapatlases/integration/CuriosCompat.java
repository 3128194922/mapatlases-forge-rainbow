package pepjebs.mapatlases.integration;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.item.MapAtlasItem;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.List;
import java.util.WeakHashMap;

public class CuriosCompat {

    private record Cached(boolean equipped, long gameTime) {
    }

    private static final WeakHashMap<Player, Cached> CURIO_CACHE = new WeakHashMap<>();

    public static ItemStack getAtlasInCurio(Player player) {
        List<SlotResult> found = CuriosApi.getCuriosHelper().findCurios(player, MapAtlasesMod.MAP_ATLAS.get());
        if (!found.isEmpty()) {
            return found.get(0).stack();
        }
        return ItemStack.EMPTY;
    }

    /**
     * Cached for one second so the fallback PlayerTickEvent does not scan Curios every tick.
     */
    public static boolean isAtlasInCurioCached(Player player) {
        long now = player.level().getGameTime();
        Cached cached = CURIO_CACHE.get(player);
        if (cached != null && now - cached.gameTime() < 20) {
            return cached.equipped();
        }
        boolean equipped = !getAtlasInCurio(player).isEmpty();
        CURIO_CACHE.put(player, new Cached(equipped, now));
        return equipped;
    }

    public static void setAtlasInCurio(Player player, boolean equipped) {
        CURIO_CACHE.put(player, new Cached(equipped, player.level().getGameTime()));
    }

    public static MapAtlasItem createAtlasItem() {
        return new CuriosAtlasItem(new Item.Properties().stacksTo(16));
    }
}
