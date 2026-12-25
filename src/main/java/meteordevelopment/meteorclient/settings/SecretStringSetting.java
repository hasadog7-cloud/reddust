/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.settings;

/**
 * A text setting whose value must never be printed to chat, the log or the clipboard.
 */
public class SecretStringSetting extends StringSetting {
    public SecretStringSetting(String name, String description) {
        super(name, description, "", null, null, null, null, null, null, true);
    }
}
