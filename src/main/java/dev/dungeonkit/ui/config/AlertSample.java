package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.alerts.Subtitle;
import dev.dungeonkit.ui.Sigil;

/**
 * Preview data for a feature's centred alert (docs/DESIGN.md "Preview"): what the config screen shows on the feature's
 * card and which sound its "Test sound" button plays. {@code colour} is already a Theme token (colourblind applied);
 * {@code subtitle} may be {@code null}.
 */
public record AlertSample(Sigil sigil, String title, Subtitle subtitle, int colour, Severity severity) {
}
