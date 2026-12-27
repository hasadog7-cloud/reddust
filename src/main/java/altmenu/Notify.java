package altmenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/** Ekranin kosesinde kisa uyari. */
class Notify {
    static void show(String title, String text) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.gui.toastManager().addToast(new SystemToast(
            SystemToast.SystemToastId.PERIODIC_NOTIFICATION, Component.literal(title), Component.literal(text))));
    }
}
