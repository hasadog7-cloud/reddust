package meteordevelopment.meteorclient.systems.modules.misc;

import meteordevelopment.meteorclient.settings.ModuleListSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.servers.ServerProfiles;
import meteordevelopment.meteorclient.utils.player.ChatUtils;

import java.util.List;

/** A button rather than an on/off module: the key or a click switches between vanilla and the previous setup. */
public class Vanilla extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<List<Module>> keep = sgGeneral.add(new ModuleListSetting.Builder()
        .name("keep-modules")
        .description("Vanilya modunda açık kalacak modüller.")
        .defaultValue(WebhookNotify.class, AutoReconnect.class)
        .build()
    );

    public Vanilla() {
        super(Categories.Misc, "vanilla", "Temiz oyun ile ayarların arasında geçiş yapar.");
    }

    @Override
    public void toggle() {
        ServerProfiles.get().toggleVanilla(keep.get());
        ChatUtils.info(ServerProfiles.get().isVanilla() ? "Vanilya modu açık." : "Vanilya modu kapalı, ayarların geri geldi.");
    }

    /** ".toggle all on" must not flip vanilla mode. */
    @Override
    public void enable() {
    }

    @Override
    public void sendToggledMsg() {
    }
}
