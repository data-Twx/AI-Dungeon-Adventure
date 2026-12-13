package com.mygdx.game;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

public class DialogScreenInventoryTest {

    @Test
    public void unchangedInventoryPreservesExistingItems() {
        List<String> existingItems = List.of("Épée", "Potion");

        assertEquals(existingItems, DialogScreen.parseInventoryItems(" Inchangé ", existingItems));
    }

    @Test
    public void parsesAndTrimsCommaSeparatedItems() {
        assertEquals(
                List.of("Clé ancienne", "Potion"),
                DialogScreen.parseInventoryItems(" Clé ancienne, , Potion  ", List.of("Épée"))
        );
    }

    @Test
    public void extractsNumberedChoicesAndKeepsNarrativeSeparate() {
        String response = "Le pont tremble sous tes pas.\n\n1. **Courir vers la tour.**\n2. Descendre dans la rivière.";

        assertEquals(
                List.of("Courir vers la tour.", "Descendre dans la rivière."),
                DialogScreen.parseChoices(response)
        );
        assertEquals("Le pont tremble sous tes pas.", DialogScreen.removeTrailingChoices(response));
    }

    @Test
    public void leavesResponseAloneWhenItDoesNotContainEnoughChoices() {
        String response = "Le pont tremble sous tes pas.\n1. Courir vers la tour.";

        assertEquals(List.of(), DialogScreen.parseChoices(response));
        assertEquals(response, DialogScreen.removeTrailingChoices(response));
    }
}
