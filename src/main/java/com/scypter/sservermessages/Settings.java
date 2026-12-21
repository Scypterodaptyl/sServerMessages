package com.scypter.sservermessages;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;

public final class Settings {

    public static final class Rule {
        private final boolean vanilla;
        private final List<String> texts;

        private Rule(boolean vanilla, List<String> texts) {
            this.vanilla = vanilla;
            this.texts = texts;
        }

        public boolean isVanilla() {
            return vanilla;
        }

        public boolean isHidden() {
            return !vanilla && texts.isEmpty();
        }

        public String getText() {
            int size = texts.size();
            if (size == 0) {
                return "";
            }
            return texts.get(size == 1 ? 0 : ThreadLocalRandom.current().nextInt(size));
        }
    }

    private static final Rule VANILLA = new Rule(true, Collections.<String>emptyList());
    private static final Rule HIDDEN = new Rule(false, Collections.<String>emptyList());

    private volatile Rule join = VANILLA;
    private volatile Rule firstJoin;
    private volatile Rule quit = VANILLA;
    private volatile Rule kick = VANILLA;
    private volatile Rule death = VANILLA;
    private volatile Rule advancement = VANILLA;
    private volatile Map<String, Rule> deathCauses = Collections.emptyMap();
    private volatile Map<String, String> causeNames = Collections.emptyMap();
    private volatile List<String> reloadMessage = Collections.emptyList();
    private volatile List<String> errorMessage = Collections.emptyList();
    private volatile List<String> noPermissionMessage = Collections.emptyList();
    private volatile List<String> welcome = Collections.emptyList();
    private volatile boolean silentEnabled = true;
    private volatile boolean hideVanished = true;
    private volatile boolean updateCheck = true;

    public void load(FileConfiguration config, Logger log) {
        join = rule(config.getConfigurationSection("join"), "join", log);
        ConfigurationSection firstJoinSection = config.getConfigurationSection("first-join");
        firstJoin = firstJoinSection == null ? null : rule(firstJoinSection, "first-join", log);
        quit = rule(config.getConfigurationSection("quit"), "quit", log);
        kick = rule(config.getConfigurationSection("kick"), "kick", log);
        advancement = rule(config.getConfigurationSection("advancement"), "advancement", log);

        ConfigurationSection deathSection = config.getConfigurationSection("death");
        death = rule(deathSection, "death", log);

        Map<String, Rule> causes = new HashMap<String, Rule>();
        Map<String, String> names = new HashMap<String, String>();
        if (deathSection != null && !"hide".equalsIgnoreCase(deathSection.getString("mode", "").trim())) {
            ConfigurationSection causeSection = deathSection.getConfigurationSection("causes");
            if (causeSection != null) {
                for (String key : causeSection.getKeys(false)) {
                    Object raw = causeSection.get(key);
                    if (raw != null) {
                        causes.put(key.toLowerCase(Locale.ROOT), text(raw));
                    }
                }
            }
            ConfigurationSection nameSection = deathSection.getConfigurationSection("names");
            if (nameSection != null) {
                for (String key : nameSection.getKeys(false)) {
                    Object raw = nameSection.get(key);
                    if (raw != null) {
                        names.put(key.toLowerCase(Locale.ROOT), String.valueOf(raw));
                    }
                }
            }
        }
        deathCauses = Collections.unmodifiableMap(causes);
        causeNames = Collections.unmodifiableMap(names);

        reloadMessage = Text.lines(config, "reload-message", "&aКонфигурация sServerMessages перезагружена.");
        errorMessage = Text.lines(config, "error-message",
                "&cОшибка в config.yml, настройки не изменены. Подробности в консоли.");
        noPermissionMessage = Text.lines(config, "no-permission-message", "&cУ вас нет прав на эту команду.");

        ConfigurationSection welcomeSection = config.getConfigurationSection("welcome");
        welcome = welcomeSection != null && welcomeSection.getBoolean("enabled", false)
                ? Text.lines(welcomeSection, "message", "")
                : Collections.<String>emptyList();

        silentEnabled = config.getBoolean("silent.enabled", true);
        hideVanished = config.getBoolean("silent.hide-vanished", true);
        updateCheck = config.getBoolean("update-check", true);
    }

    private static Rule rule(ConfigurationSection section, String name, Logger log) {
        if (section == null) {
            log.warning("В config.yml нет секции " + name + ", сообщение остаётся ванильным.");
            return VANILLA;
        }
        String mode = section.getString("mode", "vanilla").trim().toLowerCase(Locale.ROOT);
        if (mode.equals("vanilla")) {
            return VANILLA;
        }
        if (mode.equals("hide")) {
            return HIDDEN;
        }
        if (!mode.equals("replace")) {
            log.warning("В секции " + name + " неизвестный mode '" + mode + "', сообщение остаётся ванильным.");
            return VANILLA;
        }
        Object raw = section.get("message");
        return text(raw);
    }

    private static Rule text(Object raw) {
        List<?> variants = raw instanceof List ? (List<?>) raw : Collections.singletonList(raw);
        List<String> texts = new ArrayList<String>();
        for (Object variant : variants) {
            String colored = variant == null ? "" : Text.color(String.valueOf(variant));
            if (!colored.isEmpty()) {
                texts.add(colored);
            }
        }
        return texts.isEmpty() ? HIDDEN : new Rule(false, Collections.unmodifiableList(texts));
    }

    public Rule getJoin() {
        return join;
    }

    public Rule getFirstJoin() {
        Rule rule = firstJoin;
        return rule != null ? rule : join;
    }

    public Rule getQuit() {
        return quit;
    }

    public Rule getKick() {
        return kick;
    }

    public Rule getAdvancement() {
        return advancement;
    }

    public Rule getDeath(String... causeKeys) {
        Rule general = death;
        if (general.isVanilla()) {
            return general;
        }
        for (String key : causeKeys) {
            Rule specific = key == null ? null : deathCauses.get(key);
            if (specific != null) {
                return specific;
            }
        }
        return general;
    }

    public String getCauseName(String key) {
        String name = causeNames.get(key);
        return name != null ? name : Text.prettify(key);
    }

    public List<String> getReloadMessage() {
        return reloadMessage;
    }

    public List<String> getErrorMessage() {
        return errorMessage;
    }

    public List<String> getNoPermissionMessage() {
        return noPermissionMessage;
    }

    public List<String> getWelcome() {
        return welcome;
    }

    public boolean isSilentEnabled() {
        return silentEnabled;
    }

    public boolean isHideVanished() {
        return hideVanished;
    }

    public boolean isUpdateCheck() {
        return updateCheck;
    }

    public String describe() {
        return "вход " + mode(join) + ", первый вход " + mode(getFirstJoin()) + ", выход " + mode(quit) + ", кик " + mode(kick)
                + ", смерть " + mode(death) + ", достижения " + mode(advancement)
                + ", приветствие " + (welcome.isEmpty() ? "off" : "on");
    }

    private static String mode(Rule rule) {
        return rule.isVanilla() ? "vanilla" : rule.isHidden() ? "hide" : "replace";
    }
}
