package tmb.randy.tmbgriefergames.v1_8_9;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHopper;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiCrafting;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.util.Vec3;
import net.minecraft.world.chunk.Chunk;
import org.lwjgl.opengl.GL11;
import tmb.randy.tmbgriefergames.core.Const;
import tmb.randy.tmbgriefergames.core.click.Click;
import tmb.randy.tmbgriefergames.core.enums.CompressionLevel;
import tmb.randy.tmbgriefergames.core.helper.BaseHelper;
import tmb.randy.tmbgriefergames.core.menu.RezepteMenu.MinecraftRecipes;

/**
 * Wraps everything that differs between the Minecraft versions. The Helper of the other version offers the same
 * functions, so the function classes of both versions can stay identical.
 */
public class Helper extends BaseHelper {
    /** Downwards motion of the hook that counts as a bite. */
    public static final double FISH_BITE_MOTION_Y = -0.001;
    /** Whether GrieferGames accepts taking all stacks of a chest within one tick. */
    public static final boolean CAN_TAKE_ALL_AT_ONCE = true;

    private static final double REACH = 5;

    // ---------------------------------------------------------------- Basics

    public static Minecraft mc() {
        return Minecraft.getMinecraft();
    }

    public static EntityPlayerSP getPlayer() {
        return mc().thePlayer;
    }

    public static WorldClient getWorld() {
        return mc().theWorld;
    }

    // ---------------------------------------------------------------- Item stacks

    public static boolean isEmpty(ItemStack stack) {
        return stack == null || stack.stackSize <= 0;
    }

    public static int getCount(ItemStack stack) {
        return isEmpty(stack) ? 0 : stack.stackSize;
    }

    public static boolean isFullStack(ItemStack stack) {
        return !isEmpty(stack) && getCount(stack) == stack.getMaxStackSize();
    }

    public static String getRegistryName(ItemStack stack) {
        return isEmpty(stack) ? "" : Item.itemRegistry.getNameForObject(stack.getItem()).toString();
    }

    public static boolean isItem(ItemStack stack, String registryName) {
        return getRegistryName(stack).equals(registryName);
    }

    /** Same item and same metadata, the amount and the name do not matter. */
    public static boolean isSameItem(ItemStack first, ItemStack second) {
        return !isEmpty(first) && !isEmpty(second) && first.getItem() == second.getItem() && first.getMetadata() == second.getMetadata();
    }

    /** Whether at least one item of the first stack can be put onto the second one. */
    public static boolean canMerge(ItemStack stack, ItemStack target) {
        return isSameItem(stack, target) && target.isStackable() && !isFullStack(target) && ItemStack.areItemStackTagsEqual(stack, target);
    }

    public static boolean hasDurabilityLeft(ItemStack stack) {
        return !isEmpty(stack) && stack.getItemDamage() < stack.getMaxDamage();
    }

    public static List<String> getLore(ItemStack stack) {
        List<String> lore = new ArrayList<>();
        if (isEmpty(stack) || !stack.hasTagCompound())
            return lore;

        NBTTagList list = stack.getTagCompound().getCompoundTag("display").getTagList("Lore", 8);
        for (int i = 0; i < list.tagCount(); i++)
            lore.add(list.getStringTagAt(i));

        return lore;
    }

    /** The GrieferGames compression level, null if the item has a level that is not known. */
    public static CompressionLevel getCompressionLevel(ItemStack stack) {
        if (isEmpty(stack) || !stack.hasTagCompound() || !stack.getTagCompound().hasKey(CompressionLevel.NBT_KEY))
            return CompressionLevel.NONE;

        return CompressionLevel.parse(stack.getTagCompound().getString(CompressionLevel.NBT_KEY));
    }

    public static float getDestroySpeed(ItemStack stack, BlockPos pos) {
        return stack.getStrVsBlock(getBlock(pos));
    }

    // ---------------------------------------------------------------- Player inventory

    public static ItemStack getInventoryStack(int index) {
        return getPlayer().inventory.mainInventory[index];
    }

    public static ItemStack getHeldItem() {
        return getPlayer().getHeldItem();
    }

    /** The stack that is held with the mouse in an open container. */
    public static ItemStack getCursorStack() {
        return getPlayer().inventory.getItemStack();
    }

    public static int getHotbarSlot() {
        return getPlayer().inventory.currentItem;
    }

    public static void setHotbarSlot(int slot) {
        getPlayer().inventory.currentItem = slot;
    }

    public static boolean isInventoryFull() {
        return findInventorySlot(Helper::isEmpty) == -1;
    }

    public static int countInventory(Predicate<ItemStack> filter) {
        int count = 0;
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            if (filter.test(getInventoryStack(i)))
                count++;
        }
        return count;
    }

    /** First inventory index whose stack matches the filter, -1 if there is none. */
    public static int findInventorySlot(Predicate<ItemStack> filter) {
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            if (filter.test(getInventoryStack(i)))
                return i;
        }
        return -1;
    }

    // ---------------------------------------------------------------- Containers

    public static Container getContainer() {
        return getPlayer().openContainer;
    }

    /** True if a container other than the player's own inventory is open. */
    public static boolean isContainerOpen() {
        return getContainer() != getPlayer().inventoryContainer;
    }

    public static int getWindowId() {
        return getContainer().windowId;
    }

    public static int getContainerSize() {
        return getContainer().inventorySlots.size();
    }

    /** The stack in a slot of the open container, null if the slot is empty. */
    public static ItemStack getContainerStack(int slot) {
        ItemStack stack = getContainer().getSlot(slot).getStack();
        return isEmpty(stack) ? null : stack;
    }

    /** Title of the open chest, null if no chest is open. */
    public static String getChestTitle() {
        return getContainer() instanceof ContainerChest chest ? chest.getLowerChestInventory().getName() : null;
    }

    public static boolean isChestOpen(String title) {
        return title.equals(getChestTitle());
    }

    /** Translated display name of the open chest (e.g. "Endertruhe"), null if no chest is open. */
    public static String getChestDisplayName() {
        return getContainer() instanceof ContainerChest chest ? chest.getLowerChestInventory().getDisplayName().getUnformattedText() : null;
    }

    /** The server can send the title as a translation key, so it depends on the language of the client. */
    public static boolean isEnderChestOpen() {
        String title = getChestDisplayName();
        return title != null && (title.equals(Const.Item.ENDERTRUHE) || title.equals(I18n.format("container.enderchest")));
    }

    /** Number of chest slots (without the player inventory), 0 if no chest is open. */
    public static int getChestSize() {
        return getContainer() instanceof ContainerChest chest ? chest.getLowerChestInventory().getSizeInventory() : 0;
    }

    /** First slot of the open container in the given range (end excluded) whose stack matches the filter, -1 if there is none. */
    public static int findContainerSlot(int from, int to, Predicate<ItemStack> filter) {
        for (int i = from; i < to; i++) {
            ItemStack stack = getContainerStack(i);
            if (stack != null && filter.test(stack))
                return i;
        }
        return -1;
    }

    /** First empty slot of the open container in the given range (end excluded), -1 if there is none. */
    public static int findEmptySlot(int from, int to) {
        for (int i = from; i < to; i++) {
            if (getContainerStack(i) == null)
                return i;
        }
        return -1;
    }

    public static int countEmptySlots(int from, int to) {
        int count = 0;
        for (int i = from; i < to; i++) {
            if (getContainerStack(i) == null)
                count++;
        }
        return count;
    }

    /**
     * Slot of the recipe that results in the given number of gold ingots in the open recipe menu. There are
     * recipes from nuggets (1 ingot) and from a block (9 ingots).
     */
    public static int getGoldIngotRecipeSlot(int ingots) {
        int slot = findContainerSlot(MinecraftRecipes.FIRST_GOLD_INGOT_SLOT, MinecraftRecipes.LAST_GOLD_INGOT_SLOT + 1,
            stack -> isItem(stack, Const.Id.GOLD_INGOT) && getCount(stack) == ingots);
        return slot > 0 ? slot : MinecraftRecipes.GOLD_INGOT_FALLBACK;
    }

    /** Drops all matching stacks of the open container from the given slot on, optionally except for the first match. */
    public static void dropItems(int firstSlot, Predicate<ItemStack> filter, boolean keepFirst) {
        boolean keepNext = keepFirst;
        for (int i = firstSlot; i < getContainerSize(); i++) {
            ItemStack stack = getContainerStack(i);
            if (stack == null || !filter.test(stack))
                continue;

            if (!keepNext)
                dropClick(i);
            keepNext = false;
        }
    }

    /** Sends a click directly, bypassing the click queues. */
    public static void windowClick(Click click) {
        int mode = switch (click.mode()) {
            case PICKUP -> 0;
            case QUICK_MOVE -> 1;
            case THROW -> 4;
        };
        // For THROW, button 1 drops the whole stack and button 0 a single item
        int button = click.mode() == Click.Mode.THROW ? 1 : 0;
        mc().playerController.windowClick(click.windowId(), click.slot(), button, mode, getPlayer());
    }

    public static void windowClick(int slot, Click.Mode mode) {
        windowClick(new Click(getWindowId(), slot, mode));
    }

    // ---------------------------------------------------------------- Screens

    public static boolean isInventoryScreen() {
        return mc().currentScreen instanceof GuiInventory;
    }

    public static boolean isChestScreen() {
        return mc().currentScreen instanceof GuiChest;
    }

    public static boolean isCraftingScreen() {
        return mc().currentScreen instanceof GuiCrafting;
    }

    /** Screens in which queued clicks may be sent. */
    public static boolean isClickableScreen() {
        return isInventoryScreen() || isChestScreen() || isCraftingScreen();
    }

    public static void openInventory() {
        mc().displayGuiScreen(new GuiInventory(getPlayer()));
    }

    public static void closeScreen() {
        mc().displayGuiScreen(null);
        getPlayer().closeScreen();
    }

    public static void showActionBar(String message) {
        mc().ingameGUI.setRecordPlaying(message, false);
    }

    // ---------------------------------------------------------------- World

    private static MovingObjectPosition onlyBlock(MovingObjectPosition trace) {
        return trace != null && trace.typeOfHit == MovingObjectType.BLOCK ? trace : null;
    }

    /** The block in front of the player, even if an entity is in between. */
    private static MovingObjectPosition getBlockTrace() {
        return onlyBlock(getPlayer().rayTrace(REACH, 1.0F));
    }

    /** What the crosshair points at, like for a normal click. */
    private static MovingObjectPosition getCrosshairTrace() {
        return onlyBlock(mc().objectMouseOver);
    }

    public static BlockPos getBlockPosLookingAt() {
        MovingObjectPosition trace = getBlockTrace();
        return trace == null ? null : trace.getBlockPos();
    }

    public static BlockPos getBlockPosAtCrosshair() {
        MovingObjectPosition trace = getCrosshairTrace();
        return trace == null ? null : trace.getBlockPos();
    }

    public static Block getBlock(BlockPos pos) {
        return getWorld().getBlockState(pos).getBlock();
    }

    public static boolean isHopper(BlockPos pos) {
        return pos != null && getBlock(pos) instanceof BlockHopper;
    }

    /** Vector from the player's eyes to the center of the block. */
    public static double[] getDirectionTo(BlockPos pos) {
        Vec3 eyes = getPlayer().getPositionEyes(1.0F);
        return new double[] {pos.getX() + 0.5 - eyes.xCoord, pos.getY() + 0.5 - eyes.yCoord, pos.getZ() + 0.5 - eyes.zCoord};
    }

    public static void lookAtBlockPos(BlockPos pos) {
        double[] direction = getDirectionTo(pos);
        float[] yawAndPitch = getYawAndPitch(direction[0], direction[1], direction[2]);
        getPlayer().rotationYaw = yawAndPitch[0];
        getPlayer().rotationPitch = yawAndPitch[1];
    }

    /** Lowest free block above the ground (solid or liquid), searched downwards from 3 blocks above {@code pos}. */
    public static BlockPos getBlockAboveGround(BlockPos pos) {
        Chunk chunk = getWorld().getChunkFromBlockCoords(pos);
        BlockPos current = pos.up(3);
        boolean insideBlock = true;

        for (; current.getY() >= 0; current = current.down()) {
            if (insideBlock && isSolidOrLiquid(chunk, current))
                continue;

            insideBlock = false;
            if (isSolidOrLiquid(chunk, current.down()))
                break;
        }
        return current;
    }

    private static boolean isSolidOrLiquid(Chunk chunk, BlockPos pos) {
        Material material = chunk.getBlockState(pos).getBlock().getMaterial();
        return material == Material.water || material == Material.lava || material.blocksMovement() && material != Material.leaves;
    }

    // ---------------------------------------------------------------- Actions

    public static void swingArm() {
        getPlayer().swingItem();
    }

    private static void rightClickBlock(MovingObjectPosition trace) {
        if (trace != null)
            mc().playerController.onPlayerRightClick(getPlayer(), getWorld(), getHeldItem(), trace.getBlockPos(), trace.sideHit, trace.hitVec);
    }

    public static void rightClickBlockLookingAt() {
        rightClickBlock(getBlockTrace());
    }

    public static void rightClickBlockAtCrosshair() {
        rightClickBlock(getCrosshairTrace());
    }

    /** Right clicks the block like a sneaking player, without really sneaking. */
    public static void sneakRightClickBlockAtCrosshair() {
        if (getPlayer().isSneaking()) {
            rightClickBlockAtCrosshair();
            return;
        }

        NetHandlerPlayClient connection = getPlayer().sendQueue;
        connection.addToSendQueue(new C0BPacketEntityAction(getPlayer(), C0BPacketEntityAction.Action.START_SNEAKING));
        rightClickBlockAtCrosshair();
        connection.addToSendQueue(new C0BPacketEntityAction(getPlayer(), C0BPacketEntityAction.Action.STOP_SNEAKING));
    }

    /** Starts breaking (left clicks) the block the player is looking at. */
    public static void clickBlockLookingAt() {
        MovingObjectPosition trace = getBlockTrace();
        if (trace != null)
            mc().playerController.clickBlock(trace.getBlockPos(), trace.sideHit);
    }

    /** Continues breaking the block the player is looking at. */
    public static boolean damageBlockLookingAt() {
        MovingObjectPosition trace = getBlockTrace();
        return trace != null && mc().playerController.onPlayerDamageBlock(trace.getBlockPos(), trace.sideHit);
    }

    /** Uses the held item like a right click into the air. */
    public static void rightClick() {
        mc().playerController.sendUseItem(getPlayer(), getWorld(), getHeldItem());
    }

    /** Sends the "use item" packet directly, which works even while a GUI is open. */
    public static void sendUseItemPacket() {
        NetHandlerPlayClient connection = mc().getNetHandler();
        if (connection != null)
            connection.addToSendQueue(new C08PacketPlayerBlockPlacement(getHeldItem()));
    }

    /** Releases a drawn bow. Returns true if the player should switch back to the sword. */
    public static boolean releaseBow() {
        if (isItem(getHeldItem(), Const.Id.BOW))
            mc().playerController.onStoppedUsingItem(getPlayer());
        return true;
    }

    public static EntityFishHook getFishHook() {
        for (Entity entity : getWorld().loadedEntityList) {
            if (entity instanceof EntityFishHook hook && hook.angler != null && hook.angler.getUniqueID().equals(getPlayer().getUniqueID()))
                return hook;
        }
        return null;
    }

    // ---------------------------------------------------------------- Rendering

    public static void startQuads() {
        Tessellator.getInstance().getWorldRenderer().begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
    }

    public static void vertex(double x, double y, double z) {
        Tessellator.getInstance().getWorldRenderer().pos(x, y, z).endVertex();
    }

    public static void draw() {
        Tessellator.getInstance().draw();
    }
}
