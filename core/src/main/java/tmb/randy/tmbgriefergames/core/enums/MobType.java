package tmb.randy.tmbgriefergames.core.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.labymod.api.Laby;
import net.labymod.api.client.entity.Mob;
import net.labymod.api.client.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import tmb.randy.tmbgriefergames.core.Addon;

/** Mobs by their entity id, which LabyMod provides identically for all supported Minecraft versions. */
public enum MobType {
    CHICKEN,
    COW,
    PIG,
    SHEEP,
    RABBIT,
    BAT,
    SQUID,
    MOOSHROOM,
    VILLAGER,
    HORSE,
    DONKEY,
    MULE,
    OCELOT,
    WOLF,

    SPIDER,
    CAVE_SPIDER,
    ENDERMAN,
    PIGMAN("zombie_pigman"),

    ZOMBIE,
    SKELETON,
    CREEPER,
    SLIME,
    GHAST,
    ZOMBIE_VILLAGER,
    BLAZE,
    WITCH,
    ENDERMITE,
    SILVERFISH,
    GUARDIAN,
    ELDER_GUARDIAN,
    WITHER_SKELETON,
    WITHER,
    ENDER_DRAGON,
    MAGMA_CUBE,
    IRON_GOLEM("villager_golem"),
    SNOW_GOLEM("snowman");

    private static final Map<String, MobType> BY_ID = Arrays.stream(values())
        .collect(Collectors.toMap(type -> type.id, Function.identity()));

    private final String id;

    MobType() {
        this.id = name().toLowerCase(Locale.ROOT);
    }

    MobType(String id) {
        this.id = id;
    }

    /**
     * @param name the name of the mob without formatting and quantity
     * @return the type of the mob or null if it is not a known one
     */
    public static @Nullable MobType of(Mob mob, String name) {
        ResourceLocation entityId = mob.entityId();
        if (entityId == null)
            return null;

        MobType type = BY_ID.get(entityId.getPath());

        // 1.8.9 uses the same entity for all horses, only the name the game gives them differs
        if (type == HORSE) {
            if (name.equals(gameName("donkey"))) return DONKEY;
            if (name.equals(gameName("mule"))) return MULE;
        }

        return type;
    }

    private static String gameName(String key) {
        return Laby.labyAPI().minecraft().getTranslation("entity." + key + ".name");
    }

    public String displayName() {
        return Addon.translate("mobs." + name().toLowerCase(Locale.ROOT));
    }
}
