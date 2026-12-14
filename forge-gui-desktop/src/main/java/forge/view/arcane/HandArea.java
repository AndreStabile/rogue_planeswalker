/*
 * Forge: Play Magic: the Gathering.
 * Copyright (C) 2011  Nate
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package forge.view.arcane;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

import forge.gamemodes.rogue.RogueStandard;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.screens.match.CMatchUI;
import forge.toolbox.FScrollPane;
import forge.toolbox.MouseTriggerEvent;

/**
 * <p>
 * HandArea class.
 * </p>
 * 
 * @author Forge
 * @version $Id: HandArea.java 24769 2014-02-09 13:56:04Z Hellfish $
 */
public class HandArea extends CardArea {
    /** Constant <code>serialVersionUID=7488132628637407745L</code>. */
    private static final long serialVersionUID = 7488132628637407745L;

    /**
     * <p>
     * Constructor for HandArea.
     * </p>
     * TODO Make compatible with WindowBuilder
     * 
     * @param scrollPane
     */
    public HandArea(final CMatchUI matchUI, final FScrollPane scrollPane) {
        super(matchUI, scrollPane);

        this.setDragEnabled(true);
        this.setVertical(true);
        this.setMaxCardsPerRow(FModel.getPreferences().getPrefInt(FPref.UI_HAND_MAX_CARDS_PER_ROW));
        this.setNoOverlap(FModel.getPreferences().getPrefBoolean(FPref.UI_HAND_NO_OVERLAP));

        // Rogue Planeswalker: the card under the mouse stands up out of the fan
        final MouseAdapter fanHover = new MouseAdapter() {
            @Override
            public void mouseMoved(final MouseEvent e) {
                setFanFocus(getCardPanel(e.getX(), e.getY()));
            }

            @Override
            public void mouseExited(final MouseEvent e) {
                setFanFocus(null);
            }
        };
        this.addMouseMotionListener(fanHover);
        this.addMouseListener(fanHover);
    }

    /** The card standing upright in the fanned hand, if any. */
    private CardPanel fanFocus;

    /** Whether the hand is shown fanned: only in Rogue Planeswalker matches. */
    protected boolean isFanned() {
        return RogueStandard.isActive();
    }

    private void setFanFocus(final CardPanel panel) {
        if (panel == fanFocus || !isFanned()) {
            return;
        }
        fanFocus = panel;
        doLayout();
        repaint();
    }

    @Override
    public void doLayout() {
        super.doLayout();
        applyFan();
    }

    /**
     * Tilts and dips the cards of a one-row hand (see {@link HandFan}). A hand that wraps into more
     * rows, or any hand outside Rogue Planeswalker, stays as Forge lays it out.
     */
    private void applyFan() {
        final List<CardPanel> panels = getCardPanels();
        boolean oneRow = isFanned() && panels.size() > 1;
        for (final CardPanel panel : panels) {
            if (panel.getCardY() != panels.get(0).getCardY()) {
                oneRow = false;
                break;
            }
        }
        final int count = panels.size();
        for (int i = 0; i < count; i++) {
            final CardPanel panel = panels.get(i);
            final boolean upright = !oneRow || panel == fanFocus || panel == getMouseDragPanel();
            panel.setFanAngle(upright ? 0 : HandFan.angle(i, count));
            if (!upright) {
                panel.setLocation(panel.getX(), panel.getY() + HandFan.dip(i, count, panel.getCardHeight()));
            }
        }
    }

    @Override
    protected boolean cardPanelDraggable(final CardPanel panel) {
        return panel.getCard() != null;
    }

    /** {@inheritDoc} */
    @Override
    public final void mouseOver(final CardPanel panel, final MouseEvent evt) {
        getMatchUI().setCard(panel.getCard(), evt.isShiftDown());
        super.mouseOver(panel, evt);
    }

    /** {@inheritDoc} */
    @Override
    public final void mouseLeftClicked(final CardPanel panel, final MouseEvent evt) {
        getMatchUI().getGameController().selectCard(panel.getCard(), null, new MouseTriggerEvent(evt));
        super.mouseLeftClicked(panel, evt);
    }

    /** {@inheritDoc} */
    @Override
    public final void mouseRightClicked(final CardPanel panel, final MouseEvent evt) {
        getMatchUI().getGameController().selectCard(panel.getCard(), null, new MouseTriggerEvent(evt));
        super.mouseRightClicked(panel, evt);
    }
}
