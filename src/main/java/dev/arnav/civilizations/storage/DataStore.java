package dev.arnav.civilizations.storage;

import dev.arnav.civilizations.model.Application;
import dev.arnav.civilizations.model.CivMember;
import dev.arnav.civilizations.model.Civilization;
import dev.arnav.civilizations.model.ClaimRecord;
import dev.arnav.civilizations.model.ChunkPos;
import dev.arnav.civilizations.model.CivColor;
import dev.arnav.civilizations.model.Coup;
import dev.arnav.civilizations.model.InboxMessage;
import dev.arnav.civilizations.model.Invite;
import dev.arnav.civilizations.model.JoinMode;
import dev.arnav.civilizations.model.PlayerActivity;
import dev.arnav.civilizations.model.Rank;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class DataStore {
    private static final int CURRENT_SCHEMA_VERSION = 1;
    private final JavaPlugin plugin;
    private final File file;
    private final File legacyFile;

    public DataStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "civilizations-data.yml");
        this.legacyFile = new File(plugin.getDataFolder(), "data.yml");
    }

    public List<Civilization> loadCivilizations() {
        List<Civilization> civilizations = new ArrayList<>();
        YamlConfiguration yaml = loadYaml();
        if (yaml == null) {
            return civilizations;
        }
        ConfigurationSection section = yaml.getConfigurationSection("civilizations");
        if (section == null) {
            return civilizations;
        }
        for (String civId : section.getKeys(false)) {
            ConfigurationSection civSection = section.getConfigurationSection(civId);
            if (civSection == null) continue;
            Civilization civ = new Civilization(UUID.fromString(civId), civSection.getString("name", civId), civSection.getLong("created-at"));
            civ.setLastRenameAt(civSection.getLong("last-rename-at"));
            civ.setJoinMode(JoinMode.valueOf(civSection.getString("join-mode", JoinMode.OPEN.name())));
            civ.setColor(CivColor.fromName(civSection.getString("color", "GREEN"), CivColor.GREEN));
            civ.setBonusPower(civSection.getInt("bonus-power", 0));
            civ.setHome(readLocation(civSection.getConfigurationSection("home")));
            civ.setWarp(readLocation(civSection.getConfigurationSection("warp")));
            civ.setNextInboxId(civSection.getInt("next-inbox-id", 1));

            ConfigurationSection membersSection = civSection.getConfigurationSection("members");
            if (membersSection != null) {
                for (String uuidString : membersSection.getKeys(false)) {
                    ConfigurationSection memberSection = membersSection.getConfigurationSection(uuidString);
                    if (memberSection == null) continue;
                    CivMember member = new CivMember(UUID.fromString(uuidString), Rank.valueOf(memberSection.getString("rank", Rank.PEASANT.name())));
                    member.setActiveSessionStart(memberSection.getLong("active-session-start", -1L));
                    member.setLastSeen(memberSection.getLong("last-seen", 0L));
                    member.setInvitesSent(memberSection.getInt("stats.invites-sent", 0));
                    member.setApplicationsAccepted(memberSection.getInt("stats.applications-accepted", 0));
                    member.setApplicationsDenied(memberSection.getInt("stats.applications-denied", 0));
                    member.setPlayersKicked(memberSection.getInt("stats.players-kicked", 0));
                    member.setClaimsMade(memberSection.getInt("stats.claims-made", 0));
                    member.setUnclaimsMade(memberSection.getInt("stats.unclaims-made", 0));
                    member.setPromotionsDone(memberSection.getInt("stats.promotions-done", 0));
                    member.setDemotionsDone(memberSection.getInt("stats.demotions-done", 0));
                    member.setHqSetCount(memberSection.getInt("stats.hq-set-count", 0));
                    for (String session : memberSection.getStringList("sessions")) {
                        String[] parts = session.split(":");
                        if (parts.length == 2) {
                            member.getSessions().add(new long[]{Long.parseLong(parts[0]), Long.parseLong(parts[1])});
                        }
                    }
                    civ.getMembers().put(member.getUuid(), member);
                }
            }

            for (String raw : civSection.getStringList("claims")) {
                String[] parts = raw.split(":");
                if (parts.length == 4) {
                    civ.getClaimOrder().add(new ClaimRecord(new ChunkPos(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2])), Long.parseLong(parts[3])));
                }
            }
            for (String raw : civSection.getStringList("hq")) {
                String[] parts = raw.split(":");
                if (parts.length == 3) {
                    civ.getHqChunks().add(new ChunkPos(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2])));
                }
            }

            ConfigurationSection invitesSection = civSection.getConfigurationSection("invites");
            if (invitesSection != null) {
                for (String uuidString : invitesSection.getKeys(false)) {
                    ConfigurationSection inviteSection = invitesSection.getConfigurationSection(uuidString);
                    if (inviteSection == null) continue;
                    civ.getInvites().put(UUID.fromString(uuidString), new Invite(UUID.fromString(uuidString), UUID.fromString(inviteSection.getString("by")), inviteSection.getLong("created-at")));
                }
            }

            ConfigurationSection appsSection = civSection.getConfigurationSection("applications");
            if (appsSection != null) {
                for (String uuidString : appsSection.getKeys(false)) {
                    civ.getApplications().put(UUID.fromString(uuidString), new Application(UUID.fromString(uuidString), appsSection.getLong(uuidString)));
                }
            }

            for (String uuidString : civSection.getStringList("application-bans")) {
                civ.getApplicationBans().add(UUID.fromString(uuidString));
            }

            ConfigurationSection inboxSection = civSection.getConfigurationSection("inbox");
            if (inboxSection != null) {
                for (String idString : inboxSection.getKeys(false)) {
                    ConfigurationSection messageSection = inboxSection.getConfigurationSection(idString);
                    if (messageSection == null) continue;
                    civ.getInbox().add(new InboxMessage(Integer.parseInt(idString), messageSection.getLong("created-at"), messageSection.getString("title", "Notification"), messageSection.getString("body", "")));
                }
            }

            ConfigurationSection cooldowns = civSection.getConfigurationSection("coup-cooldowns");
            if (cooldowns != null) {
                for (String uuidString : cooldowns.getKeys(false)) {
                    civ.getCoupCooldowns().put(UUID.fromString(uuidString), cooldowns.getLong(uuidString));
                }
            }

            ConfigurationSection activeCoup = civSection.getConfigurationSection("active-coup");
            if (activeCoup != null) {
                Coup coup = new Coup(UUID.fromString(activeCoup.getString("starter")), activeCoup.getBoolean("hidden"), activeCoup.getLong("started-at"), activeCoup.getLong("ends-at"));
                coup.getParticipants().clear();
                for (String uuidString : activeCoup.getStringList("participants")) {
                    coup.getParticipants().add(UUID.fromString(uuidString));
                }
                civ.setActiveCoup(coup);
            }
            civilizations.add(civ);
        }
        return civilizations;
    }

    public Map<UUID, PlayerActivity> loadActivities() {
        Map<UUID, PlayerActivity> activities = new HashMap<>();
        YamlConfiguration yaml = loadYaml();
        if (yaml == null) {
            return activities;
        }
        ConfigurationSection root = yaml.getConfigurationSection("player-activity");
        if (root == null) {
            return activities;
        }
        for (String uuidString : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(uuidString);
            if (section == null) continue;
            PlayerActivity activity = new PlayerActivity(UUID.fromString(uuidString));
            activity.setActiveSessionStart(section.getLong("active-session-start", -1L));
            activity.setLastSeen(section.getLong("last-seen", 0L));
            for (String session : section.getStringList("sessions")) {
                String[] parts = session.split(":");
                if (parts.length == 2) {
                    activity.getSessions().add(new long[]{Long.parseLong(parts[0]), Long.parseLong(parts[1])});
                }
            }
            activities.put(activity.getPlayerId(), activity);
        }
        return activities;
    }

    public boolean loadPluginEnabled() {
        YamlConfiguration yaml = loadYaml();
        if (yaml == null) {
            return true;
        }
        return yaml.getBoolean("plugin-enabled", true);
    }

    public Map<UUID, Boolean> loadBorderParticlePreferences() {
        Map<UUID, Boolean> preferences = new HashMap<>();
        YamlConfiguration yaml = loadYaml();
        if (yaml == null) {
            return preferences;
        }
        ConfigurationSection root = yaml.getConfigurationSection("player-visuals.border-particles");
        if (root == null) {
            return preferences;
        }
        for (String uuidString : root.getKeys(false)) {
            preferences.put(UUID.fromString(uuidString), root.getBoolean(uuidString));
        }
        return preferences;
    }

    public void saveCivilizations(Collection<Civilization> civilizations, Map<UUID, PlayerActivity> activities, Map<UUID, Boolean> borderParticlePreferences, boolean pluginEnabled) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("schema-version", CURRENT_SCHEMA_VERSION);
        yaml.set("plugin-enabled", pluginEnabled);
        ConfigurationSection root = yaml.createSection("civilizations");
        for (Civilization civ : civilizations) {
            ConfigurationSection civSection = root.createSection(civ.getId().toString());
            civSection.set("name", civ.getName());
            civSection.set("created-at", civ.getCreatedAt());
            civSection.set("last-rename-at", civ.getLastRenameAt());
            civSection.set("join-mode", civ.getJoinMode().name());
            civSection.set("color", civ.getColor().name());
            civSection.set("bonus-power", civ.getBonusPower());
            civSection.set("next-inbox-id", civ.getNextInboxId());
            writeLocation(civSection.createSection("home"), civ.getHome());
            writeLocation(civSection.createSection("warp"), civ.getWarp());

            ConfigurationSection members = civSection.createSection("members");
            for (Map.Entry<UUID, CivMember> entry : civ.getMembers().entrySet()) {
                ConfigurationSection member = members.createSection(entry.getKey().toString());
                member.set("rank", entry.getValue().getRank().name());
                member.set("active-session-start", entry.getValue().getActiveSessionStart());
                member.set("last-seen", entry.getValue().getLastSeen());
                member.set("stats.invites-sent", entry.getValue().getInvitesSent());
                member.set("stats.applications-accepted", entry.getValue().getApplicationsAccepted());
                member.set("stats.applications-denied", entry.getValue().getApplicationsDenied());
                member.set("stats.players-kicked", entry.getValue().getPlayersKicked());
                member.set("stats.claims-made", entry.getValue().getClaimsMade());
                member.set("stats.unclaims-made", entry.getValue().getUnclaimsMade());
                member.set("stats.promotions-done", entry.getValue().getPromotionsDone());
                member.set("stats.demotions-done", entry.getValue().getDemotionsDone());
                member.set("stats.hq-set-count", entry.getValue().getHqSetCount());
                List<String> sessions = new ArrayList<>();
                for (long[] session : entry.getValue().getSessions()) {
                    sessions.add(session[0] + ":" + session[1]);
                }
                member.set("sessions", sessions);
            }

            List<String> claims = new ArrayList<>();
            for (ClaimRecord record : civ.getClaimOrder()) {
                claims.add(record.getChunk().world() + ":" + record.getChunk().x() + ":" + record.getChunk().z() + ":" + record.getClaimedAt());
            }
            civSection.set("claims", claims);

            List<String> hq = new ArrayList<>();
            for (ChunkPos chunk : civ.getHqChunks()) {
                hq.add(chunk.world() + ":" + chunk.x() + ":" + chunk.z());
            }
            civSection.set("hq", hq);

            ConfigurationSection invites = civSection.createSection("invites");
            for (Invite invite : civ.getInvites().values()) {
                ConfigurationSection inviteSection = invites.createSection(invite.getPlayerId().toString());
                inviteSection.set("by", invite.getInvitedBy().toString());
                inviteSection.set("created-at", invite.getCreatedAt());
            }

            ConfigurationSection apps = civSection.createSection("applications");
            for (Application application : civ.getApplications().values()) {
                apps.set(application.getPlayerId().toString(), application.getCreatedAt());
            }

            List<String> bans = new ArrayList<>();
            for (UUID uuid : civ.getApplicationBans()) {
                bans.add(uuid.toString());
            }
            civSection.set("application-bans", bans);

            ConfigurationSection inbox = civSection.createSection("inbox");
            for (InboxMessage message : civ.getInbox()) {
                ConfigurationSection msg = inbox.createSection(String.valueOf(message.getId()));
                msg.set("created-at", message.getCreatedAt());
                msg.set("title", message.getTitle());
                msg.set("body", message.getBody());
            }

            ConfigurationSection cooldowns = civSection.createSection("coup-cooldowns");
            for (Map.Entry<UUID, Long> entry : civ.getCoupCooldowns().entrySet()) {
                cooldowns.set(entry.getKey().toString(), entry.getValue());
            }

            if (civ.getActiveCoup() != null) {
                ConfigurationSection coup = civSection.createSection("active-coup");
                coup.set("starter", civ.getActiveCoup().getStarter().toString());
                coup.set("hidden", civ.getActiveCoup().isHidden());
                coup.set("started-at", civ.getActiveCoup().getStartedAt());
                coup.set("ends-at", civ.getActiveCoup().getEndsAt());
                List<String> participants = new ArrayList<>();
                for (UUID uuid : civ.getActiveCoup().getParticipants()) {
                    participants.add(uuid.toString());
                }
                coup.set("participants", participants);
            }
        }
        ConfigurationSection activityRoot = yaml.createSection("player-activity");
        for (PlayerActivity activity : activities.values()) {
            ConfigurationSection section = activityRoot.createSection(activity.getPlayerId().toString());
            section.set("active-session-start", activity.getActiveSessionStart());
            section.set("last-seen", activity.getLastSeen());
            List<String> sessions = new ArrayList<>();
            for (long[] session : activity.getSessions()) {
                sessions.add(session[0] + ":" + session[1]);
            }
            section.set("sessions", sessions);
        }
        ConfigurationSection visualsRoot = yaml.createSection("player-visuals");
        ConfigurationSection particleRoot = visualsRoot.createSection("border-particles");
        for (Map.Entry<UUID, Boolean> entry : borderParticlePreferences.entrySet()) {
            particleRoot.set(entry.getKey().toString(), entry.getValue());
        }
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                Bukkit.getLogger().severe("Failed to create Civilizations data folder.");
                return;
            }
            yaml.save(file);
        } catch (IOException exception) {
            Bukkit.getLogger().severe("Failed to save Civilizations data: " + exception.getMessage());
        }
    }

    private YamlConfiguration loadYaml() {
        migrateLegacyFileIfNeeded();
        if (!file.exists()) {
            return null;
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    private void migrateLegacyFileIfNeeded() {
        if (file.exists() || !legacyFile.exists()) {
            return;
        }
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                Bukkit.getLogger().severe("Failed to create Civilizations data folder for migration.");
                return;
            }
            java.nio.file.Files.copy(legacyFile.toPath(), file.toPath());
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            if (!yaml.contains("schema-version")) {
                yaml.set("schema-version", CURRENT_SCHEMA_VERSION);
                yaml.save(file);
            }
            Bukkit.getLogger().info("Migrated legacy Civilizations data.yml to civilizations-data.yml");
        } catch (IOException exception) {
            Bukkit.getLogger().severe("Failed to migrate legacy Civilizations data: " + exception.getMessage());
        }
    }

    private Location readLocation(ConfigurationSection section) {
        if (section == null || section.getString("world") == null) {
            return null;
        }
        if (Bukkit.getWorld(section.getString("world")) == null) {
            return null;
        }
        return new Location(
            Bukkit.getWorld(section.getString("world")),
            section.getDouble("x"),
            section.getDouble("y"),
            section.getDouble("z"),
            (float) section.getDouble("yaw"),
            (float) section.getDouble("pitch")
        );
    }

    private void writeLocation(ConfigurationSection section, Location location) {
        if (location == null || location.getWorld() == null) {
            section.set("world", null);
            return;
        }
        section.set("world", location.getWorld().getName());
        section.set("x", location.getX());
        section.set("y", location.getY());
        section.set("z", location.getZ());
        section.set("yaw", location.getYaw());
        section.set("pitch", location.getPitch());
    }
}
