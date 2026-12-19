package dev.dungeonkit.core.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** A registered feature's live settings: the on/off toggle plus its options. */
public final class FeatureSettings {
	static final String ENABLED = "enabled";
	static final String OPTIONS = "options";

	private final FeatureSpec spec;
	private final OptionValues options;
	private final Runnable onChange;
	private boolean enabled;

	FeatureSettings(FeatureSpec spec, Runnable onChange) {
		this.spec = spec;
		this.onChange = onChange;
		this.enabled = spec.enabledByDefault();
		this.options = new OptionValues(spec.options(), onChange);
	}

	public FeatureSpec spec() {
		return spec;
	}

	public String id() {
		return spec.id();
	}

	public boolean enabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		if (this.enabled == enabled) return;
		this.enabled = enabled;
		onChange.run();
	}

	/** Flips the toggle and returns the new state. */
	public boolean toggle() {
		setEnabled(!enabled);
		return enabled;
	}

	public OptionValues options() {
		return options;
	}

	/** Back to the registered defaults (toggle and every option). */
	public void reset() {
		if (resetSilently()) onChange.run();
	}

	/** True when the toggle and every option are at their defaults (nothing to reset). */
	public boolean isDefault() {
		return enabled == spec.enabledByDefault() && options.allDefault();
	}

	/** Back to defaults without notifying. Returns true if anything changed. */
	boolean resetSilently() {
		boolean changed = enabled != spec.enabledByDefault();
		enabled = spec.enabledByDefault();
		changed |= options.resetSilently();
		return changed;
	}

	void readSilently(JsonObject json) {
		JsonElement e = json.get(ENABLED);
		if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) enabled = e.getAsBoolean();
		JsonElement o = json.get(OPTIONS);
		if (o != null && o.isJsonObject()) options.readSilently(o.getAsJsonObject());
	}

	JsonObject toJson() {
		JsonObject out = new JsonObject();
		out.addProperty(ENABLED, enabled);
		if (!spec.options().isEmpty()) out.add(OPTIONS, options.toJson());
		return out;
	}
}
