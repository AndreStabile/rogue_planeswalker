package forge.screens.home.rogue;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

import forge.localinstance.properties.ForgeConstants;

/**
 * The Art Cards (Art Series) shown on the home screen's "New run" banner: one drawn at random
 * each time the game opens. Images come from Scryfall the first time and are kept in the cache,
 * so the next openings are instant and still work offline.
 */
public final class RogueArtCards {
  /** The list, made by tools/marca-rogue/listar-art-cards.py. */
  public static final String LIST = "art-cards.txt";

  private static Choice current;

  private RogueArtCards() {
  }

  /** One Art Card: its set, number, name, artist and image address. */
  public static final class Entry {
    public final String set;
    public final String number;
    public final String name;
    public final String artist;
    public final String url;
    /** Most Art Cards print a landscape art sideways: the turn (counter-clockwise) that stands it up. */
    public final int turn;

    Entry(String set, String number, String name, String artist, String url, int turn) {
      this.set = set;
      this.number = number;
      this.name = name;
      this.artist = artist;
      this.url = url;
      this.turn = turn;
    }

    /**
     * The cached image's file name, safe on every system. It holds the sharper PNG when Scryfall has a
     * full-colour one, else the smaller WebP; Java reads either by its content.
     */
    public String fileName() {
      return (set + "-" + number).replaceAll("[^A-Za-z0-9._-]", "_") + "-hd.img";
    }

    /** Scryfall's largest image (745x1040 PNG) of the same card, or null when the address is not Scryfall's. */
    public String hiResUrl() {
      return hiRes(url);
    }

    @Override
    public String toString() {
      return set + "/" + number + " " + name;
    }
  }

  /** What to show now and what to fetch: either may be null. */
  public static final class Choice {
    public final Entry show;
    public final Entry fetch;

    Choice(Entry show, Entry fetch) {
      this.show = show;
      this.fetch = fetch;
    }
  }

  /** Reads the list: one "set|number|name|artist|url|turn" per line; # starts a comment. */
  public static List<Entry> parse(Reader in) throws IOException {
    List<Entry> out = new ArrayList<>();
    BufferedReader r = new BufferedReader(in);
    String line;
    while ((line = r.readLine()) != null) {
      line = line.trim();
      if (line.isEmpty() || line.startsWith("#")) {
        continue;
      }
      String[] p = line.split("\\|", -1);
      if (p.length < 5 || !p[4].startsWith("https://")) {
        continue;
      }
      int turn = p.length > 5 && !p[5].isEmpty() ? Integer.parseInt(p[5].trim()) : 0;
      if (turn != 0 && turn != 90 && turn != 270) {
        continue;
      }
      out.add(new Entry(p[0], p[1], p[2], p[3], p[4], turn));
    }
    return out;
  }

  /** The list shipped with the game, or an empty one when it is missing. */
  public static List<Entry> load() {
    File file = new File(ForgeConstants.RES_DIR, "rogue/ui/brand/" + LIST);
    if (!file.isFile()) {
      return Collections.emptyList();
    }
    try (Reader in = new InputStreamReader(Files.newInputStream(file.toPath()), StandardCharsets.UTF_8)) {
      return parse(in);
    } catch (IOException e) {
      return Collections.emptyList();
    }
  }

  /**
   * Draws this opening's Art Card. When it is already cached it shows right away. Otherwise a
   * random cached one shows now (if any) and the drawn one is fetched: it shows when it arrives
   * if nothing else could, and otherwise is ready for a later opening.
   */
  public static Choice choose(List<Entry> all, Random rnd, Predicate<Entry> cached) {
    if (all.isEmpty()) {
      return new Choice(null, null);
    }
    Entry drawn = all.get(rnd.nextInt(all.size()));
    if (cached.test(drawn)) {
      return new Choice(drawn, null);
    }
    List<Entry> ready = new ArrayList<>();
    for (Entry e : all) {
      if (cached.test(e)) {
        ready.add(e);
      }
    }
    Entry now = ready.isEmpty() ? null : ready.get(rnd.nextInt(ready.size()));
    return new Choice(now, drawn);
  }

  /** Up to n random cards not cached yet, besides the one drawn: fetched too, so the choice grows fast. */
  public static List<Entry> more(List<Entry> all, Random rnd, Predicate<Entry> cached, Entry besides, int n) {
    List<Entry> missing = new ArrayList<>();
    for (Entry e : all) {
      if (e != besides && !cached.test(e)) {
        missing.add(e);
      }
    }
    Collections.shuffle(missing, rnd);
    return new ArrayList<>(missing.subList(0, Math.min(n, missing.size())));
  }

  /** The image with its art standing up: turned counter-clockwise by 0, 90 or 270 degrees. */
  public static BufferedImage upright(BufferedImage img, int turn) {
    if (turn != 90 && turn != 270) {
      return img;
    }
    int w = img.getWidth();
    int h = img.getHeight();
    BufferedImage out = new BufferedImage(h, w, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = out.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
    if (turn == 90) {
      g.translate(0, w); // (x, y) -> (y, w - x)
      g.rotate(-Math.PI / 2);
    } else {
      g.translate(h, 0); // (x, y) -> (h - y, x)
      g.rotate(Math.PI / 2);
    }
    g.drawImage(img, 0, 0, null);
    g.dispose();
    return out;
  }

  /** The planeswalkers' Art Cards, shown on the character choice instead of their cards. */
  public static final String CHARACTERS = "character-art.txt";

  /** The Art Cards of the screen of a freed planeswalker. They stand, and focus is how far down to cut them. */
  public static final String FREED = "freed-art.txt";

  private static Map<String, CharacterArt> characters;
  private static Map<String, CharacterArt> freed;

  /** One planeswalker's Art Card, and where to centre the crop when its art lies. */
  public static final class CharacterArt {
    public final Entry entry;
    public final double focus;

    CharacterArt(Entry entry, double focus) {
      this.entry = entry;
      this.focus = focus;
    }
  }

  /** Reads "card|set|number|name|artist|url|turn|focus" lines, keyed by the planeswalker's card. */
  public static Map<String, CharacterArt> parseCharacters(Reader in) throws IOException {
    Map<String, CharacterArt> out = new LinkedHashMap<>();
    BufferedReader r = new BufferedReader(in);
    String line;
    while ((line = r.readLine()) != null) {
      line = line.trim();
      if (line.isEmpty() || line.startsWith("#")) {
        continue;
      }
      String[] p = line.split("\\|", -1);
      if (p.length < 8 || !p[5].startsWith("https://")) {
        continue;
      }
      int turn = Integer.parseInt(p[6].trim());
      if (turn != 0 && turn != 90 && turn != 270) {
        continue;
      }
      double focus = Math.max(0, Math.min(1, Double.parseDouble(p[7].trim())));
      out.put(p[0], new CharacterArt(new Entry(p[1], p[2], p[3], p[4], p[5], turn), focus));
    }
    return out;
  }

  /** The planeswalkers' Art Cards shipped with the game, loaded once. */
  public static synchronized Map<String, CharacterArt> characters() {
    if (characters == null) {
      characters = loadCharacters(CHARACTERS);
    }
    return characters;
  }

  /** The Art Cards for the screen of a freed planeswalker. Those without one keep the art of the choice. */
  public static synchronized Map<String, CharacterArt> freed() {
    if (freed == null) {
      freed = loadCharacters(FREED);
    }
    return freed;
  }

  private static Map<String, CharacterArt> loadCharacters(String list) {
    File file = new File(ForgeConstants.RES_DIR, "rogue/ui/brand/" + list);
    if (file.isFile()) {
      try (Reader in = new InputStreamReader(Files.newInputStream(file.toPath()), StandardCharsets.UTF_8)) {
        return parseCharacters(in);
      } catch (IOException | RuntimeException e) {
        // without the list the cards themselves are shown
      }
    }
    return Collections.emptyMap();
  }

  /**
   * The Art Card as a card-shaped picture: its art stood up and, when that art is wide, cropped
   * to a card's shape around the focus (0 is the left edge, 1 the right).
   */
  public static BufferedImage portrait(BufferedImage img, int turn, double focus) {
    BufferedImage up = upright(img, turn);
    int w = up.getWidth();
    int h = up.getHeight();
    if (w <= h) {
      return up; // an upright Art Card already has a card's shape
    }
    int cardW = Math.round(h * 2.5f / 3.5f);
    int x = (int) Math.round(focus * w - cardW / 2.0);
    x = Math.max(0, Math.min(w - cardW, x));
    // round corners, as the Art Cards that already stand have
    BufferedImage out = new BufferedImage(cardW, h, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = out.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    int arc = Math.round(cardW * 0.1f);
    g.fillRoundRect(0, 0, cardW, h, arc, arc);
    g.setComposite(AlphaComposite.SrcIn);
    g.drawImage(up, 0, 0, cardW, h, x, 0, x + cardW, h, null);
    g.dispose();
    return out;
  }

  /** The folder the images are kept in. */
  public static File cacheDir() {
    return new File(ForgeConstants.CACHE_DIR, "rogue-art");
  }

  /** The cached image: the sharp one, else the smaller JPG an earlier version kept, while that one is fetched. */
  public static File fileOf(Entry e) {
    File hd = hdFileOf(e);
    if (hd.length() > 0) {
      return hd;
    }
    File old = new File(cacheDir(), (e.set + "-" + e.number).replaceAll("[^A-Za-z0-9._-]", "_") + ".jpg");
    return old.length() > 0 ? old : hd;
  }

  static File hdFileOf(Entry e) {
    return new File(cacheDir(), e.fileName());
  }

  /** This opening's choice, drawn once per launch. */
  public static synchronized Choice current() {
    if (current == null) {
      current = choose(load(), new Random(), RogueArtCards::isCached);
    }
    return current;
  }

  /** A few more cards to fetch in the background this opening, for the next ones. */
  public static List<Entry> moreToFetch(int n) {
    // cards kept only in the older, smaller JPG count as missing here, so they are fetched sharp again
    return more(load(), new Random(), e -> hdFileOf(e).length() > 0, current().fetch, n);
  }

  public static boolean isCached(Entry e) {
    return fileOf(e).length() > 0;
  }

  /** Fetches an image into the cache; true when it is there afterwards. */
  public static boolean fetch(Entry e) {
    File target = hdFileOf(e);
    if (target.length() > 0) {
      return true;
    }
    File dir = target.getParentFile();
    if (!dir.isDirectory() && !dir.mkdirs()) {
      return false;
    }
    File part = new File(dir, e.fileName() + ".part");
    String hiRes = e.hiResUrl();
    if (hiRes != null && download(hiRes, part, target) && !isPalettePng(target)) {
      return true;
    }
    // some sets only have a 64-colour PNG, which bands: the smaller WebP looks better
    return download(e.url, part, target);
  }

  /** The PNG address of a Scryfall "display" WebP, or null. */
  static String hiRes(String url) {
    if (url == null || !url.startsWith("https://cards.scryfall.io/display/")) {
      return null;
    }
    int q = url.indexOf('?');
    String path = q < 0 ? url : url.substring(0, q);
    if (!path.endsWith(".webp")) {
      return null;
    }
    return "https://cards.scryfall.io/png/" + path.substring("https://cards.scryfall.io/display/".length(),
        path.length() - 5) + ".png";
  }

  /** True for a PNG that stores a colour palette instead of full colour (byte 25 of the header is 3). */
  static boolean isPalettePng(File f) {
    byte[] head = new byte[26];
    try (InputStream in = Files.newInputStream(f.toPath())) {
      int n = 0;
      while (n < head.length) {
        int r = in.read(head, n, head.length - n);
        if (r < 0) {
          return false;
        }
        n += r;
      }
    } catch (IOException ex) {
      return false;
    }
    boolean png = head[1] == 'P' && head[2] == 'N' && head[3] == 'G';
    return png && head[25] == 3;
  }

  private static boolean download(String url, File part, File target) {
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
