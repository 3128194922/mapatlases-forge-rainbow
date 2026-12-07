package pepjebs.mapatlases.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.PlatStuff;

public enum EntityMarkerType {
    BOSS("boss_entity"),
    HOSTILE("hostile_entity"),
    NEUTRAL("neutral_entity"),
    PASSIVE("passive_entity");

    private final ResourceLocation texture;

    EntityMarkerType(String name) {
        this.texture = MapAtlasesMod.res("textures/map_marker/" + name + ".png");
    }

    public ResourceLocation texture() {
        return texture;
    }

    public static EntityMarkerType of(LivingEntity entity) {
        EntityType<?> type = entity.getType();
        if (entity instanceof EnderDragon || entity instanceof WitherBoss
                || entity instanceof Warden || PlatStuff.isBoss(type)) {
            return BOSS;
        }
        if (entity instanceof Enemy || type.getCategory() == MobCategory.MONSTER) {
            return HOSTILE;
        }
        if (entity instanceof NeutralMob) {
            return NEUTRAL;
        }
        return PASSIVE;
    }
}
