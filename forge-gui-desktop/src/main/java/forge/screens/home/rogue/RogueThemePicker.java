package forge.screens.home.rogue;

import forge.gamemodes.rogue.RogueDeck;
import forge.gamemodes.rogue.RogueOwnPath;
import forge.gamemodes.rogue.RogueStandard;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * "Make my own path" (André, 26/12/2026): the theme choice, after NeoForge's Ascent setup (AscentThemePicker). Three
 * tabs (creature types, mechanics, play styles), a search, "Surprise me", and the deck's colors; the choice builds a
 * 30-card deck of the theme from the mode's Standard cards and a random relic.
 */
final class RogueThemePicker {

  private static final String WUBRG = "WUBRG";
  private static final int COLUMNS = 4;

  private final JDialog dialog;
  private final Map<RogueOwnPath.Kind, NeoLook.Button> tabs = new EnumMap<>(RogueOwnPath.Kind.class);
  private final Map<Character, NeoLook.Button> colors = new LinkedHashMap<>();
  private final JTextField search = NeoLook.input(RogueStandard.message("lblRogueStdPathSearch"));
  private final JPanel chips = new JPanel(new GridLayout(0, COLUMNS, 8, 8));
  private final JLabel chosen = new NeoLook.SymbolLabel(NeoLook.font(14), NeoLook.SUMMARY);
  private final NeoLook.Button start = new NeoLook.Button(RogueStandard.message("lblRogueStdPathStart"),
      NeoLook.Button.Kind.PRIMARY);
  private RogueOwnPath.Kind kind = RogueOwnPath.Kind.TRIBE;
  private RogueOwnPath.Theme theme;
  private RogueDeck result;

  private RogueThemePicker(Component parent) {
    dialog = new JDialog(JOptionPane.getFrameForComponent(parent), RogueStandard.message("lblRogueStdPathTitle"), true);
    JPanel body = new JPanel(new BorderLayout(0, 12)) {
      @Override
      protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setPaint(new GradientPaint(0, 0, NeoLook.BG_TOP, 0, getHeight(), NeoLook.BG_DEEP));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
      }
    };
    body.setBorder(BorderFactory.createEmptyBorder(18, 24, 16, 24));
    dialog.setContentPane(body);
    body.add(head(), BorderLayout.NORTH);
    body.add(center(), BorderLayout.CENTER);
    body.add(footer(), BorderLayout.SOUTH);
    dialog.setSize(1040, 760);
    dialog.setLocationRelativeTo(dialog.getOwner());
    refresh();
  }

  /** Opens the choice and waits: the new character, or null if the player went back. */
  static RogueDeck pick(Component parent) {
    RogueThemePicker picker = new RogueThemePicker(parent);
    picker.dialog.setVisible(true);
    return picker.result;
  }

  private JComponent head() {
    JPanel head = new JPanel();
    head.setOpaque(false);
    head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
    head.add(left(NeoLook.label(RogueStandard.message("lblRogueStdPathName").toUpperCase(), NeoLook.bold(11), NeoLook.ACCENT)));
    head.add(left(NeoLook.label(RogueStandard.message("lblRogueStdPathTitle"), RogueFonts.title(31), NeoLook.TITLE)));
    head.add(Box.createVerticalStrut(4));
    head.add(left(NeoLook.label(RogueStandard.message("lblRogueStdPathPitch") + " "
        + RogueStandard.message("lblRogueStdPathRelic"), NeoLook.font(13), NeoLook.SUMMARY)));
    head.add(Box.createVerticalStrut(14));

    JPanel tabRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    tabRow.setOpaque(false);
    for (RogueOwnPath.Kind k : RogueOwnPath.Kind.values()) {
      String key = k == RogueOwnPath.Kind.TRIBE ? "lblRogueStdPathTabTribe"
          : k == RogueOwnPath.Kind.MECHANIC ? "lblRogueStdPathTabMechanic" : "lblRogueStdPathTabStyle";
      NeoLook.Button tab = new NeoLook.Button(RogueStandard.message(key), NeoLook.Button.Kind.SEGMENT);
      tab.setName("themeTab" + k);
      tab.addActionListener(e -> {
        kind = k;
        refresh();
      });
      tabs.put(k, tab);
      tabRow.add(tab);
    }
    head.add(left(tabRow));
    head.add(Box.createVerticalStrut(10));

    JPanel searchRow = new JPanel(new BorderLayout(10, 0));
    searchRow.setOpaque(false);
    search.setName("themeSearch");
    search.getDocument().addDocumentListener(new DocumentListener() {
      @Override public void insertUpdate(DocumentEvent e) { refresh(); }
      @Override public void removeUpdate(DocumentEvent e) { refresh(); }
      @Override public void changedUpdate(DocumentEvent e) { refresh(); }
    });
    searchRow.add(search, BorderLayout.CENTER);
    NeoLook.Button surprise = new NeoLook.Button(RogueStandard.message("lblRogueStdPathSurprise"),
        NeoLook.Button.Kind.SECONDARY);
    surprise.setName("themeSurprise");
    surprise.addActionListener(e -> {
      RogueOwnPath.Theme t = RogueOwnPath.surprise(colorSet(), new Random());
      if (t != null) {
        kind = t.kind();
        search.setText("");
        theme = t;
        refresh();
      }
    });
    searchRow.add(surprise, BorderLayout.EAST);
    searchRow.setAlignmentX(Component.LEFT_ALIGNMENT);
    head.add(searchRow);
    head.add(Box.createVerticalStrut(10));

    JPanel colorRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    colorRow.setOpaque(false);
    colorRow.add(NeoLook.label(RogueStandard.message("lblRogueStdPathColors"), NeoLook.font(12.5f), NeoLook.CAPTION));
    for (char ch : WUBRG.toCharArray()) {
      NeoLook.Button f = new NeoLook.Button(String.valueOf(ch), NeoLook.Button.Kind.FILTER);
      f.setName("themeColor" + ch);
      f.addActionListener(e -> {
        if (!f.isOn() && colorSet().length() >= 2) {
          return; // one or two colors, as in NeoForge
        }
        f.setOn(!f.isOn());
        refresh();
      });
      colors.put(ch, f);
      colorRow.add(f);
    }
    head.add(left(colorRow));
    return head;
  }

  private JComponent center() {
    chips.setOpaque(false);
    JPanel wrap = new JPanel(new BorderLayout());
    wrap.setOpaque(false);
    wrap.add(chips, BorderLayout.NORTH);
    JScrollPane scroll = new JScrollPane(wrap);
    scroll.setOpaque(false);
    scroll.getViewport().setOpaque(false);
    scroll.setBorder(BorderFactory.createLineBorder(NeoLook.CATALOGUE_LINE));
    scroll.getVerticalScrollBar().setUnitIncrement(24);
    return scroll;
  }

  private JComponent footer() {
    JPanel footer = new JPanel(new BorderLayout(12, 0));
    footer.setOpaque(false);
    footer.add(chosen, BorderLayout.CENTER);
    JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    buttons.setOpaque(false);
    NeoLook.Button back = new NeoLook.Button(RogueStandard.message("lblRogueStdPathBack"), NeoLook.Button.Kind.SECONDARY);
    back.addActionListener(e -> dialog.dispose());
    start.setName("themeStart");
    start.addActionListener(e -> {
      if (theme == null) {
        return;
      }
      result = RogueOwnPath.character(theme, colorSet(), System.nanoTime());
      if (result != null) {
        dialog.dispose();
      }
    });
    buttons.add(back);
    buttons.add(start);
    footer.add(buttons, BorderLayout.EAST);
    return footer;
  }

  private String colorSet() {
    StringBuilder sb = new StringBuilder();
    for (Map.Entry<Character, NeoLook.Button> e : colors.entrySet()) {
      if (e.getValue().isOn()) {
        sb.append(e.getKey());
      }
    }
    return sb.toString();
  }

  private void refresh() {
    for (Map.Entry<RogueOwnPath.Kind, NeoLook.Button> e : tabs.entrySet()) {
      e.getValue().setOn(e.getKey() == kind);
    }
    String set = colorSet();
    if (theme != null && RogueOwnPath.deckColors(theme, set) == null) {
      theme = null;
    }
    chips.removeAll();
    List<RogueOwnPath.Theme> list = RogueOwnPath.options(kind, set);
    int shown = 0;
    for (RogueOwnPath.Theme t : list) {
      if (!t.matches(search.getText()) && !RogueOwnPath.matchesLabel(t, search.getText())) {
        continue;
      }
      NeoLook.Button chip = new NeoLook.Button(RogueOwnPath.label(t) + "  \u00b7  " + RogueOwnPath.cardsIn(t, set),
          NeoLook.Button.Kind.SEGMENT);
      chip.setName("theme:" + t.id());
      chip.setOn(theme != null && theme.id().equals(t.id()));
      chip.addActionListener(e -> {
        theme = t;
        refresh();
      });
      chips.add(chip);
      shown++;
    }
    for (int i = shown; i % COLUMNS != 0; i++) {
      JPanel filler = new JPanel();
      filler.setOpaque(false);
      chips.add(filler);
    }
    if (shown == 0) {
      chips.add(NeoLook.label(RogueStandard.message("lblRogueStdPathNone"), NeoLook.font(13), NeoLook.WARN));
    }
    if (theme == null) {
      chosen.setText(RogueStandard.message("lblRogueStdPathNoTheme"));
      chosen.setForeground(NeoLook.DIM);
    } else {
      String deckColors = RogueOwnPath.deckColors(theme, set);
      chosen.setText(RogueOwnPath.label(theme) + "  \u00b7  " + RogueStandard.message("lblRogueStdPathCards",
          RogueOwnPath.cardsIn(theme, set)) + "  \u00b7  " + deckColors.replaceAll("(.)", "{$1}"));
      chosen.setForeground(NeoLook.TITLE);
    }
    start.setEnabled(theme != null);
    chips.revalidate();
    chips.repaint();
  }

  private static JComponent left(JComponent c) {
    JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    row.setOpaque(false);
    row.add(c);
    row.setAlignmentX(Component.LEFT_ALIGNMENT);
    return row;
  }
}
