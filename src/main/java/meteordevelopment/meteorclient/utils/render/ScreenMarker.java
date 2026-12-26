/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.utils.render;

import meteordevelopment.meteorclient.events.render.Render2DEvent;
import meteordevelopment.meteorclient.renderer.text.TextRenderer;
import meteordevelopment.meteorclient.utils.render.color.Color;
import org.joml.Vector3d;

/** Screen space helpers for distance labels. Call NametagUtils.to2D before {@link #label} so the text scale is set. */
public class ScreenMarker {
    public static void label(Render2DEvent event, double x, double y, String string, Color color) {
        TextRenderer text = TextRenderer.get();
        NametagUtils.begin(new Vector3d(x, y, 0), event.graphics);
        text.beginBig(event.graphics);
        text.render(string, -text.getWidth(string, true) / 2, 0, color, true);
        text.end();
        NametagUtils.end(event.graphics);
    }
}
