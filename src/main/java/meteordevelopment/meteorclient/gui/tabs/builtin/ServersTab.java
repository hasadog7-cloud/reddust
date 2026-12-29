package meteordevelopment.meteorclient.gui.tabs.builtin;

import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.tabs.Tab;
import meteordevelopment.meteorclient.gui.tabs.TabScreen;
import meteordevelopment.meteorclient.gui.tabs.WindowTabScreen;
import meteordevelopment.meteorclient.gui.widgets.containers.WTable;
import meteordevelopment.meteorclient.gui.widgets.input.WTextBox;
import meteordevelopment.meteorclient.gui.widgets.pressable.WButton;
import meteordevelopment.meteorclient.gui.widgets.pressable.WConfirmedButton;
import meteordevelopment.meteorclient.systems.servers.ServerProfiles;
import meteordevelopment.meteorclient.utils.Utils;
import net.minecraft.client.gui.screens.Screen;

import static meteordevelopment.meteorclient.MeteorClient.mc;

public class ServersTab extends Tab {
    public ServersTab() {
        super("Servers");
    }

    @Override
    public TabScreen createScreen(GuiTheme theme) {
        return new ServersScreen(theme, this);
    }

    @Override
    public boolean isScreen(Screen screen) {
        return screen instanceof ServersScreen;
    }

    private static class ServersScreen extends WindowTabScreen {
        public ServersScreen(GuiTheme theme, Tab tab) {
            super(theme, tab);
        }

        @Override
        public void initWidgets() {
            ServerProfiles profiles = ServerProfiles.get();

            if (!Utils.canUpdate() || profiles.current().isEmpty()) {
                add(theme.label("Kopyalama ve şablonlar için bir dünyaya ya da sunucuya gir."));
                return;
            }

            String applied = profiles.appliedTemplate();
            add(theme.label("Şu an: " + profiles.current()));

            if (applied != null) {
                add(theme.label("Açık şablon: " + applied));
                WButton close = add(theme.button("Şablonu kapat (önceki halin döner)")).expandX().widget();
                close.action = () -> {
                    profiles.closeTemplate();
                    reload();
                };
            }

            add(theme.horizontalSeparator("Başka yerden kopyala")).expandX();
            WTable servers = add(theme.table()).expandX().minWidth(300).widget();

            for (String server : profiles.servers()) {
                if (server.equals(profiles.current())) continue;

                servers.add(theme.label(server)).expandCellX();
                WConfirmedButton copy = servers.add(theme.confirmedButton("Kopyala", "Üzerine yaz")).widget();
                copy.action = () -> {
                    profiles.copyFrom(server);
                    reload();
                };
                servers.row();
            }

            add(theme.horizontalSeparator("Şablonlar")).expandX();
            WTable templates = add(theme.table()).expandX().widget();

            for (String template : profiles.templates()) {
                templates.add(theme.label(template)).expandCellX();

                WButton open = templates.add(theme.button("Aç")).widget();
                open.action = () -> {
                    profiles.openTemplate(template);
                    reload();
                };

                WConfirmedButton apply = templates.add(theme.confirmedButton("Kalıcı uygula", "Onayla")).widget();
                apply.action = () -> {
                    profiles.applyTemplate(template);
                    reload();
                };

                WConfirmedButton update = templates.add(theme.confirmedButton("Güncelle", "Onayla")).widget();
                update.action = () -> profiles.saveTemplate(template);

                WConfirmedButton delete = templates.add(theme.confirmedButton("Sil", "Onayla")).widget();
                delete.action = () -> {
                    profiles.deleteTemplate(template);
                    reload();
                };

                templates.row();
            }

            WTextBox name = add(theme.textBox("", "Yeni şablon adı")).expandX().widget();
            WButton create = add(theme.button("Şu anki halden şablon oluştur")).expandX().widget();
            create.action = () -> {
                String cleaned = ServerProfiles.clean(name.get());
                // An existing template is only overwritten through its update button
                if (cleaned.isEmpty() || profiles.templates().contains(cleaned)) return;

                profiles.saveTemplate(cleaned);
                reload();
            };
        }
    }
}
