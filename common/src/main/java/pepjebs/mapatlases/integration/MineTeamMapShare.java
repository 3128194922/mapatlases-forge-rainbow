package pepjebs.mapatlases.integration;

import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.platform.Platform;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.UUID;

/**
 * Optional MineTeam integration. Uses reflection so MapAtlases still works
 * when MineTeam is absent.
 */
public final class MineTeamMapShare {

    private static final String API_CLASS = "com.xiaohunao.mine_team.api.MineTeamAPI";
    private static Method getTeamName;
    private static boolean resolved;

    private MineTeamMapShare() {
    }

    /**
     * A shared atlas index key for non-white teams; otherwise the atlas UUID
     * keeps a private index.
     */
    public static String indexKey(Player player, UUID atlasId, @Nullable Integer scale) {
        if (!MapAtlasesConfig.teamShareMaps.get() || !Platform.isModLoaded("mine_team")) {
            return atlasId.toString();
        }
        String team = getTeamName(player);
        if (isWhite(team)) {
            return atlasId.toString();
        }
        String teamKey = "team:" + team.toLowerCase(Locale.ROOT);
        return scale == null ? teamKey + ":pending" : teamKey + ":" + scale;
    }

    @Nullable
    public static String getTeamName(Player player) {
        if (!Platform.isModLoaded("mine_team")) {
            return null;
        }
        try {
            if (!resolved) {
                Class<?> api = Class.forName(API_CLASS);
                getTeamName = api.getMethod("getTeamName", Object.class);
                resolved = true;
            }
            if (getTeamName == null) {
                return null;
            }
            Object value = getTeamName.invoke(null, player);
            return value == null ? null : String.valueOf(value);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean isWhite(@Nullable String teamName) {
        return teamName == null || teamName.isBlank()
                || "white".equalsIgnoreCase(teamName);
    }
}
