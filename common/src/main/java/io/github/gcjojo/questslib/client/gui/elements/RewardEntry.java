package io.github.gcjojo.questslib.client.gui.elements;

import io.github.gcjojo.liblib.client.gui.GuiScreen;
import io.github.gcjojo.liblib.client.gui.elements.GuiBoxContainer;
import io.github.gcjojo.liblib.client.gui.elements.GuiElement;
import net.minecraft.world.phys.Vec2;

public class RewardEntry extends GuiBoxContainer {

    public RewardEntry(GuiScreen screen, GuiElement... elements) {
        super(screen, 0, 0, BoxDirection.Horizontal);
        setChildrenMargin(4);

        for (GuiElement element : elements) addChild(element);
        setSize(new Vec2(getContentsWidth(), getContentsHeight()));

        for (GuiElement element : elements)
            element.setDrawOffset(new Vec2(0, (getHeight() - element.getHeight()) * 0.5f));
    }

}
