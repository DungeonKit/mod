package dev.dungeonkit.ui.config;

import dev.dungeonkit.ui.Sigil;

/**
 * Preview data for a feature whose output is a toast (docs/DESIGN.md "Preview"): what the config screen shows on the
 * feature's card, drawn by the code of the live toasts. {@code colour} is a Theme token; {@code body} may be {@code null}.
 */
public record ToastSample(Sigil sigil, String title, String body, int colour) {
}
