package io.github.benbiradam.forkioama.client;

import net.minecraft.client.resources.language.I18n;

/** Words in the player's language as a plain string. */
final class I18nText {
    private I18nText() {}

    static String of(String key, Object... with) {
        return I18n.get(key, with);
    }
}
