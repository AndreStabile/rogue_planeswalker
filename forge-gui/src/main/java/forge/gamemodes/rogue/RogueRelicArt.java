package forge.gamemodes.rogue;

import forge.gamemodes.rogue.effect.ChestEffect;
import forge.localinstance.properties.ForgeConstants;
import forge.util.FileUtil;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * The art of each Rogue Planeswalker relic. The relics are custom cards with no picture, so each one is drawn with the
 * art of an Art Series card (an Art Card) chosen for its theme, listed in res/rogue/ui/relic-art.txt. The art is
 * downloaded from Scryfall on first use and kept in the cache folder, as the home screen's Art Cards are. The desktop
 * draws it in the art box of the generated card, and the browser gets a card drawn by the web server.
 */
public final class RogueRelicArt {
    /**
     * One relic's art: where it is downloaded from, who painted it, the Art Card it comes from, and the percentage of
     * its height to leave out at the top and at the foot, where a few pictures show a piece of their card's frame.
     */
    public record Entry(String relicId, String url, String artist, String artCard, int trimTop, int trimBottom) { }

    private static final String LIST = "rogue/ui/relic-art.txt";
    private static final String RELIC_CARD_PREFIX = "Rogue Relic - ";
    private static volatile Map<String, Entry> entries;
    private static final Set<String> DOWNLOADING = Collections.newSetFromMap(new ConcurrentHashMap<>()); // newKeySet is missing on iOS
    private static final Map<String, List<Runnable>> WAITING = new ConcurrentHashMap<>();
    private static final List<Consumer<String>> LISTENERS = new CopyOnWriteArrayList<>();

    private RogueRelicArt() {
    }

    /** The listed relics, by relic id. */
    public static Map<String, Entry> entries() {
        Map<String, Entry> loaded = entries;
        if (loaded == null) {
            loaded = parse(FileUtil.readFile(ForgeConstants.RES_DIR + LIST));
            entries = loaded;
        }
        return loaded;
    }

    /** Reads the list's lines: "relic id|art address|artist|Art Card", and optionally "|top,bottom" to trim. Comments and broken lines are skipped. */
    static Map<String, Entry> parse(List<String> lines) {
        Map<String, Entry> map = new LinkedHashMap<>();
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            String[] parts = trimmed.split("\\|");
            if (parts.length < 4 || !parts[1].startsWith("https://")) {
                continue;
            }
            String[] trim = parts.length > 4 && parts[4].matches("\\d{1,2},\\d{1,2}") ? parts[4].split(",") : new String[] {"0", "0"};
            map.put(parts[0], new Entry(parts[0], parts[1], parts[2], parts[3], Integer.parseInt(trim[0]), Integer.parseInt(trim[1])));
        }
        return Collections.unmodifiableMap(map);
    }

    /** The relic a card shows, by the card's name ("Rogue Relic - Serra's Aegis"), or null when it is no relic with art. */
    public static String relicIdOfCard(String cardName) {
        if (cardName == null || !cardName.startsWith(RELIC_CARD_PREFIX)) {
            return null;
        }
        for (ChestEffect relic : ChestEffect.values()) {
            if (relic.isStandardRelic() && entries().containsKey(relic.getId())
                && (cardName.equals(relic.getEffectCardReference()) || cardName.equals(RELIC_CARD_PREFIX + relic.getDisplayName()))) {
                return relic.getId();
            }
        }
        return null;
    }

    /** The relic's entry, or null. */
    public static Entry entry(String relicId) {
        return relicId == null ? null : entries().get(relicId);
    }

    /** Where the relic's art is kept once downloaded. */
    public static File file(String relicId) {
        return new File(ForgeConstants.CACHE_DIR, "rogue-art" + File.separator + "relics" + File.separator + relicId + ".jpg");
    }

    /** The relic's downloaded art, or null when it has not arrived yet. */
    public static File cached(String relicId) {
        if (entry(relicId) == null) {
            return null;
        }
        File file = file(relicId);
        return file.isFile() && file.length() > 0 ? file : null;
    }

    /** Called with the relic id each time a relic's art arrives, so a screen that drew the relic without art draws it again. */
    public static void addArrivalListener(Consumer<String> listener) {
        LISTENERS.add(listener);
    }

    /**
     * Downloads the relic's art in the background, unless it is saved already. arrived runs once it is saved, also when
     * the download was already under way for another screen.
     */
    public static void fetch(String relicId, Runnable arrived) {
        if (entry(relicId) == null || cached(relicId) != null) {
            return;
        }
        if (arrived != null) {
            WAITING.computeIfAbsent(relicId, k -> new CopyOnWriteArrayList<>()).add(arrived);
        }
        if (!DOWNLOADING.add(relicId)) {
            return;
        }
        Thread thread = new Thread(() -> downloadNow(relicId), "Rogue relic art " + relicId);
        thread.setDaemon(true);
        thread.start();
    }

    /** Downloads every relic's art that is not saved yet, one after another, in the background. */
    public static void fetchAll() {
        List<String> missing = new ArrayList<>();
        for (String relicId : entries().keySet()) {
            if (cached(relicId) == null) {
                missing.add(relicId);
            }
        }
        if (missing.isEmpty()) {
            return;
        }
        Thread thread = new Thread(() -> {
            for (String relicId : missing) {
                if (cached(relicId) == null && DOWNLOADING.add(relicId)) {
                    downloadNow(relicId);
                }
            }
        }, "Rogue relic art");
        thread.setDaemon(true);
        thread.start();
    }

    /** Called by the thread that claimed the relic's download. */
    private static void downloadNow(String relicId) {
        boolean saved;
        try {
            saved = download(entry(relicId).url(), file(relicId));
        } finally {
            DOWNLOADING.remove(relicId);
        }
        List<Runnable> waiting = WAITING.remove(relicId);
        if (!saved) {
            return;
        }
        if (waiting != null) {
            for (Runnable arrived : waiting) {
                arrived.run();
            }
        }
        for (Consumer<String> listener : LISTENERS) {
            listener.accept(relicId);
        }
    }

    private static boolean download(String url, File target) {
        File folder = target.getParentFile();
        if (folder != null && !folder.isDirectory() && !folder.mkdirs()) {
            return false;
        }
        File part = new File(target.getPath() + ".part");
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("User-Agent", "RoguePlaneswalker/1.0 (Forge)");
            conn.setRequestProperty("Accept", "image/*");
            if (conn.getResponseCode() != 200) {
                return false;
            }
            try (InputStream in = conn.getInputStream()) {
                Files.copy(in, part.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return target.length() > 0;
        } catch (IOException | RuntimeException ex) {
            part.delete();
            return false;
        }
    }
}
