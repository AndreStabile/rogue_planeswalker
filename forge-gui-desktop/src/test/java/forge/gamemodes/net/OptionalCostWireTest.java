package forge.gamemodes.net;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.AITest;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.card.CounterEnumType;
import forge.game.cost.Cost;
import forge.game.cost.CostPutCounter;
import forge.game.cost.PaymentDecision;
import forge.game.player.Player;
import forge.game.spellability.OptionalCost;
import forge.game.spellability.OptionalCostValue;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.localinstance.properties.ForgeConstants;
import io.netty.handler.codec.serialization.ClassResolvers;

/**
 * A player in the browser is asked over the network whether to pay a spell's optional cost. A cost that cannot be sent
 * loses the question, and clicking the card does nothing: that was Requiting Hex.
 */
public class OptionalCostWireTest extends AITest {

    @SuppressWarnings("unchecked")
    private static <T> T roundTrip(final T value) throws Exception {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new CObjectOutputStream(bytes, false, null, -1, false)) {
            out.writeObject(value);
        }
        try (CObjectInputStream in = new CObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()),
                ClassResolvers.cacheDisabled(null), null)) {
            return (T) in.readObject();
        }
    }

    /** The optional costs a card script offers: the static ability and the keywords GameActionUtil.getOptionalCostValues reads. */
    private static List<String> optionalCosts(final String script) {
        final List<String> costs = new ArrayList<>();
        for (final String line : script.split("\\R")) {
            if (line.startsWith("S:Mode$ OptionalCost")) {
                for (final String param : line.split("\\|")) {
                    if (param.trim().startsWith("Cost$")) {
                        costs.add(param.trim().substring(5).trim());
                    }
                }
            } else if (line.startsWith("K:Kicker:")) {
                costs.addAll(List.of(line.substring(9).split(":")));
            } else if (line.startsWith("K:Buyback:") || line.startsWith("K:Entwine:") || line.startsWith("K:MayFlashCost:")) {
                costs.add(line.split(":")[2]);
            }
        }
        return costs;
    }

    @Test
    public void everyOptionalCostReachesTheBrowser() throws Exception {
        final Map<String, String> lost = new TreeMap<>();
        int asked = 0;
        final List<Path> scripts;
        try (Stream<Path> files = Files.walk(Paths.get(ForgeConstants.CARD_DATA_DIR))) {
            scripts = files.filter(f -> f.toString().endsWith(".txt")).collect(Collectors.toList());
        }
        for (final Path script : scripts) {
            for (final String text : optionalCosts(Files.readString(script))) {
                final ArrayList<OptionalCostValue> question = new ArrayList<>();
                question.add(new OptionalCostValue(OptionalCost.Generic, new Cost(text, false)));
                asked++;
                try {
                    Assert.assertEquals(roundTrip(question).get(0).toString(), question.get(0).toString());
                } catch (final Exception e) {
                    lost.put(script.getFileName().toString(), text + ": " + e);
                }
            }
        }
        Assert.assertTrue(asked > 100, "Only " + asked + " optional costs were found");
        Assert.assertEquals(lost.toString(), "{}");
    }

    @Test
    public void aBlightCostThatCameBackFromTheBrowserIsPaid() throws Exception {
        final Game game = initAndCreateGame();
        final Player player = game.getPlayers().get(1);
        final Card creature = addCard("Hill Giant", player);
        final Card hex = addCardToZone("Requiting Hex", player, ZoneType.Hand);
        final SpellAbility sa = hex.getFirstSpellAbility();
        sa.setActivatingPlayer(player);

        final CostPutCounter blight = roundTrip(new Cost("Blight<1>", false)).getCostPartByType(CostPutCounter.class);
        Assert.assertTrue(blight.canPay(sa, player, false));
        Assert.assertTrue(blight.payAsDecided(player, PaymentDecision.card(creature), sa, false));
        Assert.assertEquals(creature.getCounters(CounterEnumType.M1M1), 1);
    }
}
