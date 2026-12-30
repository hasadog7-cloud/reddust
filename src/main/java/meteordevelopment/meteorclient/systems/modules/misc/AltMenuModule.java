/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.systems.modules.misc;

import altmenu.AltMenu;
import altmenu.Allowed;
import com.mojang.blaze3d.platform.InputConstants;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.meteor.KeyInputEvent;
import meteordevelopment.meteorclient.events.meteor.MouseClickEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.widgets.WWidget;
import meteordevelopment.meteorclient.gui.widgets.containers.WTable;
import meteordevelopment.meteorclient.gui.widgets.pressable.WCheckbox;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.friends.Friend;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.misc.Keybind;
import meteordevelopment.meteorclient.utils.misc.input.KeyAction;
import meteordevelopment.orbit.EventHandler;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** The AltMenu card: a click opens AltMenu, the settings hold its keys and the players to ignore. */
public class AltMenuModule extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Keybind> openKey = sgGeneral.add(new KeybindSetting.Builder()
        .name("open-key")
        .description("AltMenu'yu açan tuş.")
        .defaultValue(Keybind.none())
        .build()
    );

    private final Setting<Keybind> mainKey = sgGeneral.add(new KeybindSetting.Builder()
        .name("main-account-key")
        .description("Ana hesaba geçen tuş.")
        .defaultValue(Keybind.none())
        .build()
    );

    private final Setting<List<String>> ignored = sgGeneral.add(new StringListSetting.Builder()
        .name("ignored-friends")
        .visible(() -> false)
        .build()
    );

    private int ticks;

    public AltMenuModule() {
        super(Categories.Misc, "altmenu", "AltMenu hesap menüsünü açar.");

        // Keys and the friend list work although this card is never "on"
        autoSubscribe = false;
        MeteorClient.EVENT_BUS.subscribe(this);

        importOldKeys();
    }

    /** A click on the card, its key and the toggle command all open the menu. */
    @Override
    public void toggle() {
        AltMenu.open(mc.gui.screen());
    }

    @Override
    public WWidget getWidget(GuiTheme theme) {
        WTable table = theme.table();
        table.add(theme.label("\"Oyuncu: ÇIK\" açıkken bu arkadaşlar gelirse karakter çıkmasın:"));
        table.row();

        if (!Friends.get().iterator().hasNext()) {
            table.add(theme.label("Liste boş. Önce Arkadaşlar sekmesinden isim ekle."));
            return table;
        }

        for (Friend friend : Friends.get()) {
            WTable line = table.add(theme.table()).widget();
            WCheckbox box = line.add(theme.checkbox(ignored.get().contains(friend.getName()))).widget();
            box.action = () -> {
                List<String> list = new ArrayList<>(ignored.get());
                list.remove(friend.getName());
                if (box.checked) list.add(friend.getName());
                ignored.set(list);
                publish();
            };
            line.add(theme.label(friend.getName()));
            table.row();
        }

        return table;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (ticks++ % 20 == 0) publish();
    }

    private void publish() {
        Set<String> names = new HashSet<>();
        Set<UUID> ids = new HashSet<>();

        for (Friend friend : Friends.get()) {
            if (!ignored.get().contains(friend.getName())) continue;
            names.add(friend.getName());
            if (friend.getId() != null) ids.add(friend.getId());
        }

        Allowed.set(names, ids);
    }

    @EventHandler
    private void onKey(KeyInputEvent event) {
        if (event.action != KeyAction.Press || mc.gui.screen() != null) return;

        if (openKey.get().matches(event.input)) AltMenu.open(null);
        else if (mainKey.get().matches(event.input)) AltMenu.toMain();
    }

    @EventHandler
    private void onMouse(MouseClickEvent event) {
        if (event.action != KeyAction.Press || mc.gui.screen() != null) return;

        if (openKey.get().matches(event.input)) AltMenu.open(null);
        else if (mainKey.get().matches(event.input)) AltMenu.toMain();
    }

    /** Takes over the keys that were assigned to the separate AltMenu mod in Minecraft's controls. */
    private void importOldKeys() {
        Path options = FabricLoader.getInstance().getGameDir().resolve("options.txt");
        if (!Files.exists(options)) return;

        try {
            for (String line : Files.readAllLines(options)) {
                if (line.startsWith("key_key.altmenu.open:")) importKey(openKey, line);
                else if (line.startsWith("key_key.altmenu.main:")) importKey(mainKey, line);
            }
        } catch (IOException | IllegalArgumentException e) {
            MeteorClient.LOG.warn("Could not read the old AltMenu keys: {}", e.getClass().getSimpleName());
        }
    }

    private void importKey(Setting<Keybind> setting, String line) {
        String name = line.substring(line.indexOf(':') + 1).strip();
        // Right Shift opens reddustpanel itself
        if (name.equals("key.keyboard.right.shift") || name.equals("key.keyboard.unknown")) return;

        InputConstants.Key key = InputConstants.getKey(name);
        setting.set(key.getType() == InputConstants.Type.MOUSE ? Keybind.fromButton(key.getValue()) : Keybind.fromKey(key.getValue()));
    }
}
