package tmb.randy.tmbgriefergames.core;

import net.labymod.api.reference.annotation.Referenceable;

@Referenceable
public interface IConnect {
    void loadFunctions();

    /** How many lines the chat of Minecraft currently shows. */
    int countVisibleChatLines();
}