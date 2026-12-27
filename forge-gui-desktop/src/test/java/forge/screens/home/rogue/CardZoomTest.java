package forge.screens.home.rogue;

import java.awt.Dimension;
import java.awt.Rectangle;

import org.testng.Assert;
import org.testng.annotations.Test;

public class CardZoomTest {
    private static final Dimension WINDOW = new Dimension(1400, 900);

    @Test
    public void theZoomGoesAfterTheCardAndNeverOverIt() {
        final Rectangle card = new Rectangle(40, 300, 146, 204);
        final Rectangle zoom = CardZoom.place(card, WINDOW);
        Assert.assertTrue(zoom.x > card.x + card.width);
        Assert.assertTrue(new Rectangle(WINDOW).contains(zoom));
    }

    @Test
    public void atTheRightEdgeItGoesBeforeTheCard() {
        final Rectangle row = new Rectangle(930, 850, 440, 40);
        final Rectangle zoom = CardZoom.place(row, WINDOW);
        Assert.assertTrue(zoom.x + zoom.width < row.x);
        Assert.assertTrue(new Rectangle(WINDOW).contains(zoom));
    }

    @Test
    public void aSmallWindowShrinksItInsideTheEdges() {
        final Dimension small = new Dimension(600, 400);
        final Rectangle zoom = CardZoom.place(new Rectangle(200, 0, 146, 204), small);
        Assert.assertTrue(new Rectangle(small).contains(zoom));
        Assert.assertEquals(zoom.width / (double) zoom.height, 372 / 520.0, 0.01);
    }
}
