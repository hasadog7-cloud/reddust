package altmenu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Yazilar okunsun diye arkasi koyu ekran. */
class DarkScreen extends Screen {
    DarkScreen(Component title) { super(title); }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractBackground(g, mouseX, mouseY, delta);
        g.fill(0, 0, width, height, 0xE6000000);
    }
}
