package dev.polygonys.detect;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Reports created when a check goes above the limit. Newest first. */
public final class Protocols {
    public record Entry(UUID id, String reporter, String suspect, String date, String reason) {}

    public static final List<Entry> LIST = new ArrayList<>();
    private static final Set<String> REPORTED = new HashSet<>(); // one per player and check per game session

    private Protocols() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("polygonys_protocols.txt");
    }

    public static void load() {
        if (!Files.exists(file())) return;
        try {
            for (String line : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
                String[] p = line.split("\t");
                if (p.length == 5) LIST.add(0, new Entry(UUID.fromString(p[0]), p[1], p[2], p[3], p[4]));
            }
        } catch (IOException | IllegalArgumentException e) {
            PolygonysDetectClient.LOGGER.warn("Could not read protocols", e);
        }
    }

    public static void report(UUID id, String suspect, String check, long percent) {
        Minecraft mc = Minecraft.getInstance();
        if (percent <= 70 || mc.player == null || !REPORTED.add(id + check)) return;
        Entry entry = new Entry(id, mc.player.getScoreboardName(), suspect,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")),
                "4.2, " + check + " " + percent + "%");
        LIST.add(0, entry);
        mc.player.displayClientMessage(Component.literal("[PolyDetector] Новый протокол: " + suspect + " ("
                + check + " " + percent + "%)").withStyle(ChatFormatting.RED), false);
        String line = String.join("\t", id.toString(), entry.reporter(), suspect, entry.date(), entry.reason()) + "\n";
        try {
            Files.writeString(file(), line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            PolygonysDetectClient.LOGGER.warn("Could not save protocol", e);
        }
    }
}
