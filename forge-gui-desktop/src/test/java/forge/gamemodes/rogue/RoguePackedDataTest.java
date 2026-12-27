package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.card.CardEdition;
import forge.item.PaperCard;
import forge.localinstance.properties.ForgeConstants;
import org.testng.annotations.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotSame;

/** What makes the game open and answer faster (André, 27/12/2026): decks read only once, and folders of small files shipped as one zip. */
public class RoguePackedDataTest extends AITest {

    private static Map<PaperCard, Integer> cards(RogueDeck deck) {
        Map<PaperCard, Integer> cards = new HashMap<>();
        for (Map.Entry<PaperCard, Integer> card : deck.getStartDeck().getMain()) {
            cards.put(card.getKey(), card.getValue());
        }
        return cards;
    }

    /** How many different cards the deck's reward pool still offers. Drawing them all empties it. */
    private static int rewards(RogueDeck deck) {
        return deck.drawRewardOptions(Integer.MAX_VALUE, null).size();
    }

    @Test
    public void aRunNeverChangesTheDecksOfTheNextOne() {
        List<RogueDeck> first = RogueConfig.loadRogueDecks();
        Map<String, Map<PaperCard, Integer>> decks = first.stream().collect(Collectors.toMap(RogueDeck::getName, RoguePackedDataTest::cards, (a, b) -> a));
        Map<String, Integer> rewards = first.stream().collect(Collectors.toMap(RogueDeck::getName, RoguePackedDataTest::rewards, (a, b) -> a));
        for (RogueDeck deck : first) {
            PaperCard card = deck.getStartDeck().getMain().toFlatList().get(0);
            deck.getStartDeck().getMain().removeAll(card);
            deck.setDescription("changed");
        }
        first.clear();

        List<RogueDeck> second = RogueConfig.loadRogueDecks();
        assertFalse(second.isEmpty());
        for (RogueDeck deck : second) {
            assertEquals(cards(deck), decks.get(deck.getName()), deck.getName());
            assertEquals(Integer.valueOf(rewards(deck)), rewards.get(deck.getName()), deck.getName());
            assertFalse("changed".equals(deck.getDescription()), deck.getName());
        }
        assertNotSame(RogueConfig.loadRogueDecks().get(0), second.get(0));
    }

    @Test
    public void editionsReadTheSameFromTheirZip() throws IOException {
        Path folder = Files.createTempDirectory("editions");
        Path zip = folder.resolve(CardEdition.Reader.PACK);
        File[] files = new File(ForgeConstants.EDITIONS_DIR).listFiles((dir, name) -> name.endsWith(".txt"));
        Path old = folder.resolve(files[0].getName());
        try {
            try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
                for (File file : files) {
                    out.putNextEntry(new ZipEntry(file.getName()));
                    Files.copy(file.toPath(), out);
                    out.closeEntry();
                }
            }
            Map<String, CardEdition> loose = new CardEdition.Reader(new File(ForgeConstants.EDITIONS_DIR)).readAll();
            Map<String, CardEdition> packed = new CardEdition.Reader(folder.toFile()).readAll();
            assertEquals(packed.keySet(), loose.keySet());
            // Unpacking a release over an older one leaves both
            Files.copy(files[0].toPath(), old);
            assertEquals(new CardEdition.Reader(folder.toFile()).readAll().keySet(), loose.keySet());
            for (Map.Entry<String, CardEdition> edition : loose.entrySet()) {
                CardEdition other = packed.get(edition.getKey());
                assertEquals(other.getName(), edition.getValue().getName());
                assertEquals(other.getDate(), edition.getValue().getDate());
                assertEquals(other.getAllCardsInSet().size(), edition.getValue().getAllCardsInSet().size(), edition.getKey());
            }
        } finally {
            Files.deleteIfExists(zip);
            Files.deleteIfExists(old);
            Files.delete(folder);
        }
    }
}
