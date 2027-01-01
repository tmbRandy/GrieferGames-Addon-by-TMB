package tmb.randy.tmbgriefergames.v1_12_2.mixins;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import tmb.randy.tmbgriefergames.core.functions.chat.optimized.VisibleChatLines;

@Mixin(GuiNewChat.class)
public abstract class MixinGuiNewChat implements VisibleChatLines {

    /** The wrapped lines, starting with the newest one. */
    @Shadow
    @Final
    private List<ChatLine> drawnChatLines;

    @Shadow
    public abstract boolean getChatOpen();

    @Shadow
    public abstract int getLineCount();

    @Override
    public int tmbgriefergames$countVisibleLines() {
        int now = Minecraft.getMinecraft().ingameGUI.getUpdateCounter();
        int count = 0;
        for (ChatLine line : drawnChatLines) {
            // The closed chat hides lines after ten seconds
            if (count >= getLineCount() || !getChatOpen() && now - line.getUpdatedCounter() >= 200) break;
            count++;
        }
        return count;
    }
}
