package tmb.randy.tmbgriefergames.core.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.labymod.api.Laby;
import net.labymod.api.client.entity.Mob;
import net.labymod.api.client.gui.icon.Icon;
import net.labymod.api.client.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import tmb.randy.tmbgriefergames.core.Addon;

/** Mobs by their entity id, which LabyMod provides identically for all supported Minecraft versions. */
public enum MobType {
    CHICKEN("chicken", 64, 32, 3, 4, 4, 4),
    COW("cow/cow", 64, 32, 6, 6, 8, 8),
    PIG("pig/pig", 64, 32, 8, 8, 8, 8),
    SHEEP("sheep/sheep", 64, 32, 8, 8, 6, 6),
    RABBIT("rabbit/brown", 64, 32, 37, 5, 5, 4),
    BAT("bat", 64, 64, 6, 6, 6, 6),
    SQUID("squid", 64, 32, 12, 12, 12, 12),
    MOOSHROOM("cow/mooshroom", 64, 32, 6, 6, 8, 8),
    VILLAGER("villager/villager", 64, 64, 8, 10, 8, 8),
    HORSE("horse/horse_brown", 128, 128, 1, 7, 5, 5),
    DONKEY("horse/donkey", 128, 128, 1, 7, 5, 5),
    MULE("horse/mule", 128, 128, 1, 7, 5, 5),
    OCELOT("cat/ocelot", 64, 32, 5, 5, 5, 4),
    WOLF("wolf/wolf", 64, 32, 4, 4, 6, 6),

    SPIDER("spider/spider", 64, 32, 40, 12, 8, 8),
    CAVE_SPIDER("spider/cave_spider", 64, 32, 40, 12, 8, 8),
    ENDERMAN("enderman/enderman", 64, 32, 8, 8, 8, 8),
    PIGMAN("zombie_pigman", "zombie_pigman", 64, 64, 8, 8, 8, 8),

    ZOMBIE("zombie/zombie", 64, 64, 8, 8, 8, 8),
    SKELETON("skeleton/skeleton", 64, 32, 8, 8, 8, 8),
    CREEPER("creeper/creeper", 64, 32, 8, 8, 8, 8),
    SLIME("slime/slime", 64, 32, 8, 8, 8, 8),
    GHAST("ghast/ghast", 64, 32, 16, 16, 16, 16),
    ZOMBIE_VILLAGER("zombie_villager/zombie_villager", 64, 64, 8, 10, 8, 8),
    BLAZE("blaze", 64, 32, 8, 8, 8, 8),
    WITCH("witch", 64, 128, 8, 10, 8, 8),
    ENDERMITE("endermite", 64, 32, 2, 2, 4, 3),
    SILVERFISH("silverfish", 64, 32, 2, 2, 3, 2),
    GUARDIAN("guardian", 64, 64, 16, 16, 12, 12),
    ELDER_GUARDIAN("guardian_elder", 64, 64, 16, 16, 12, 12),
    WITHER_SKELETON("skeleton/wither_skeleton", 64, 32, 8, 8, 8, 8),
    WITHER("wither/wither", 64, 64, 8, 8, 8, 8),
    ENDER_DRAGON("enderdragon/dragon", 256, 256, 128, 46, 16, 16),
    MAGMA_CUBE("slime/magmacube", 64, 32, 8, 8, 8, 8),
    IRON_GOLEM("villager_golem", "iron_golem", 128, 128, 8, 10, 8, 8),
    SNOW_GOLEM("snowman", "snowman", 64, 64, 8, 8, 8, 8);

    private static final Map<String, MobType> BY_ID = Arrays.stream(values())
        .collect(Collectors.toMap(type -> type.id, Function.identity()));

    private final String id;
    private final Icon face;

    MobType(String texture, int textureWidth, int textureHeight, int faceX, int faceY, int faceWidth, int faceHeight) {
        this(null, texture, textureWidth, textureHeight, faceX, faceY, faceWidth, faceHeight);
    }

    /**
     * @param id      the entity id if it differs from the name of the constant
     * @param texture the entity texture of the game, followed by its size and the part of it that shows the face
     */
    MobType(String id, String texture, int textureWidth, int textureHeight, int faceX, int faceY, int faceWidth, int faceHeight) {
        this.id = id == null ? name().toLowerCase(Locale.ROOT) : id;
        this.face = Icon.sprite(ResourceLocation.create("minecraft", "textures/entity/" + texture + ".png"),
            faceX, faceY, faceWidth, faceHeight, textureWidth, textureHeight);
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

    public Icon face() {
        return face;
    }

    public String displayName() {
        return Addon.translate("mobs." + name().toLowerCase(Locale.ROOT));
    }
}

