package com.mygdx.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class DialogScreen implements Screen {
    private static final Path SAVE_FILE = Path.of("save_story.txt");
    private static final Color BACKGROUND_COLOR = new Color(0.08f, 0.08f, 0.12f, 1f);

    private final Stage stage;
    private final Skin skin;
    private final MainGame game;
    private final TextArea storyTextArea;
    private final ScrollPane storyScrollPane;
    private final TextField userInputField;
    private final TextButton submitButton;
    private final Label backendLabel;
    private final MistralClient mistralClient;
    private final com.badlogic.gdx.scenes.scene2d.ui.List<String> inventoryList;
    private final ArrayList<String> inventory = new ArrayList<>();
    private boolean generating = false;
    private boolean scrollToEnd = false;

    public DialogScreen(MainGame game) {
        this.game = game;
        this.stage = new Stage(new ScreenViewport());
        this.skin = buildSkin();
        this.mistralClient = new MistralClient();

        String initialText = loadSave();
        if (initialText == null) {
            initialText = "Bienvenue dans AI Dungeon Adventure !\nDécrivez votre héros ou la scène de départ...";
        }
        this.storyTextArea = new TextArea(initialText, skin);
        storyTextArea.setDisabled(true);
        // NE PAS appeler setPrefRows() ici : une hauteur préférée fixe empêche
        // le ScrollPane de détecter que le contenu dépasse la zone visible.
        storyTextArea.setCursorPosition(initialText.length());
        // Le TextArea ne capte plus la souris/molette : les événements de scroll
        // passent directement au ScrollPane parent.
        storyTextArea.setTouchable(Touchable.disabled);

        this.storyScrollPane = new ScrollPane(storyTextArea, skin);
        storyScrollPane.setFlickScroll(true);
        storyScrollPane.setFadeScrollBars(false);
        storyScrollPane.setScrollingDisabled(false, false);
        storyScrollPane.setOverscroll(false, false);

        this.userInputField = new TextField("", skin);
        userInputField.setMessageText("Entrez votre choix ou une action... (Entrée pour envoyer)");

        this.submitButton = new TextButton("Soumettre", skin);
        submitButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                handleUserInput();
            }
        });

        TextButton resetButton = new TextButton("Nouvelle partie", skin);
        resetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (generating) return;
                mistralClient.resetHistory();
                game.setHeroClass("");
                storyTextArea.setText("Nouvelle partie ! Décrivez votre héros ou la scène de départ...");
                inventory.clear();
                inventoryList.setItems(toArray(inventory));
                saveStory();
                requestScrollToBottom();
            }
        });

        // Entrée = soumettre
        stage.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) {
                    handleUserInput();
                    return true;
                }
                return false;
            }
        });

        this.backendLabel = new Label(mistralClient.getBackendLabel(), skin);
        backendLabel.setColor(new Color(0.55f, 0.85f, 0.55f, 1f));

        // Panneau d'inventaire
        this.inventoryList = new com.badlogic.gdx.scenes.scene2d.ui.List<>(skin);
        inventoryList.setItems(toArray(inventory));
        ScrollPane inventoryScroll = new ScrollPane(inventoryList, skin);
        inventoryScroll.setFadeScrollBars(false);
        // Désactive le scroll horizontal dans l'inventaire
        inventoryScroll.setScrollingDisabled(true, false);

        Table table = new Table();
        table.setFillParent(true);
        table.center();
        table.add(new Label("Histoire Interactive", skin, "title")).colspan(4).padBottom(10).row();
        table.add(backendLabel).colspan(4).padBottom(15).row();
        table.add(storyScrollPane).width(720).height(420).padRight(15).padBottom(20);
        Table side = new Table();
        side.add(new Label("🎒 Inventaire", skin)).padBottom(8).row();
        side.add(inventoryScroll).width(190).height(420);
        table.add(side).colspan(3).padBottom(20).row();
        table.add(userInputField).width(500).padRight(10);
        table.add(submitButton).padRight(10);
        table.add(resetButton).colspan(2);

        stage.addActor(table);
        Gdx.input.setInputProcessor(stage);

        // Initialisation de l'inventaire avec l'arme/classe par défaut
        updateDefaultInventory();
    }

    /**
     * Détecte la classe du héros à partir de la saisie du joueur.
     */
    private void detectHeroClass(String input) {
        if (game.getHeroClass() != null && !game.getHeroClass().isEmpty()) return;
        String lower = input.toLowerCase();
        if (lower.contains("guerrier") || lower.contains("chevalier") || lower.contains("barbare")) {
            game.setHeroClass("guerrier");
        } else if (lower.contains("sorcier") || lower.contains("mage") || lower.contains("enchanteur")) {
            game.setHeroClass("sorcier");
        } else if (lower.contains("druide")) {
            game.setHeroClass("druide");
        } else if (lower.contains("nain")) {
            game.setHeroClass("nain");
        } else if (lower.contains("voleur") || lower.contains("assassin") || lower.contains("rôdeur") || lower.contains("rodeur")) {
            game.setHeroClass("voleur");
        } else if (lower.contains("archer") || lower.contains("ranger")) {
            game.setHeroClass("archer");
        } else if (lower.contains("prêtre") || lower.contains("pretre") || lower.contains("paladin") || lower.contains("clerc")) {
            game.setHeroClass("prêtre");
        }
        updateDefaultInventory();
    }

    /**
     * Met à jour l'inventaire avec l'arme/classe par défaut du héros.
     */
    private void updateDefaultInventory() {
        inventory.clear();
        String heroClass = game.getHeroClass();
        if (heroClass != null && !heroClass.isEmpty()) {
            switch (heroClass.toLowerCase()) {
                case "guerrier":
                    inventory.add("⚔️ Épée du guerrier");
                    break;
                case "sorcier":
                    inventory.add("🪄 Sceptre du sorcier");
                    break;
                case "druide":
                    inventory.add("🌿 Bâton du druide");
                    break;
                case "nain":
                    inventory.add("🪓 Hache du nain");
                    break;
                case "voleur":
                    inventory.add("🗡️ Dague du voleur");
                    break;
                case "archer":
                    inventory.add("🏹 Arc de l'archer");
                    break;
                case "prêtre":
                    inventory.add("✨ Masse du prêtre");
                    break;
                default:
                    inventory.add("✋ Mains nues");
            }
        }
        inventoryList.setItems(toArray(inventory));
    }

    private static String[] toArray(List<String> list) {
        return list.toArray(new String[0]);
    }

    private static Skin buildSkin() {
        Skin skin = new Skin();
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        skin.add("white", new Texture(pixmap));
        pixmap.dispose();

        BitmapFont font = new BitmapFont();
        skin.add("default-font", font);

        Drawable buttonUp = skin.newDrawable("white", new Color(0.28f, 0.28f, 0.36f, 1f));
        Drawable buttonDown = skin.newDrawable("white", new Color(0.16f, 0.16f, 0.22f, 1f));
        Drawable fieldBg = skin.newDrawable("white", new Color(0.13f, 0.13f, 0.18f, 1f));
        Drawable cursor = skin.newDrawable("white", Color.WHITE);
        Drawable selection = skin.newDrawable("white", new Color(0.30f, 0.50f, 0.85f, 0.6f));
        Drawable listBg = skin.newDrawable("white", new Color(0.10f, 0.10f, 0.14f, 0.9f));
        Drawable listSel = skin.newDrawable("white", new Color(0.25f, 0.35f, 0.55f, 0.8f));

        skin.add("default", new Label.LabelStyle(font, Color.WHITE));
        skin.add("title", new Label.LabelStyle(font, new Color(0.95f, 0.85f, 0.45f, 1f)));

        TextButton.TextButtonStyle textButtonStyle = new TextButton.TextButtonStyle(buttonUp, buttonDown, buttonUp, font);
        textButtonStyle.fontColor = Color.WHITE;
        skin.add("default", textButtonStyle);

        TextField.TextFieldStyle textFieldStyle = new TextField.TextFieldStyle(font, Color.WHITE, cursor, selection, fieldBg);
        skin.add("default", textFieldStyle);

        ScrollPane.ScrollPaneStyle scrollPaneStyle = new ScrollPane.ScrollPaneStyle();
        scrollPaneStyle.background = skin.newDrawable("white", new Color(0.10f, 0.10f, 0.14f, 0.9f));
        scrollPaneStyle.hScrollKnob = skin.newDrawable("white", new Color(0.40f, 0.40f, 0.50f, 1f));
        scrollPaneStyle.vScrollKnob = skin.newDrawable("white", new Color(0.40f, 0.40f, 0.50f, 1f));
        scrollPaneStyle.hScroll = skin.newDrawable("white", new Color(0.20f, 0.20f, 0.26f, 1f));
        scrollPaneStyle.vScroll = skin.newDrawable("white", new Color(0.20f, 0.20f, 0.26f, 1f));
        skin.add("default", scrollPaneStyle);

        com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle listStyle =
                new com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle(font, Color.WHITE, Color.WHITE, listSel);
        listStyle.background = listBg;
        skin.add("default", listStyle);

        return skin;
    }

    private void requestScrollToBottom() {
        this.scrollToEnd = true;
    }

    /** Scroll vers le bas, appliqué dans render() quand le layout est à jour. */
    private void applyScrollToBottom() {
        storyScrollPane.layout();
        storyScrollPane.setScrollY(storyScrollPane.getMaxY());
    }

    /**
     * Extrait la ligne INVENTAIRE: de la réponse du MJ et met à jour le panneau.
     * On conserve l'arme/classe par défaut et on ajoute les artefacts trouvés.
     */
    private String extractInventory(String generated) {
        String marker = "INVENTAIRE:";
        int idx = generated.toUpperCase().lastIndexOf(marker);
        if (idx < 0) return generated;

        String invLine = generated.substring(idx + marker.length()).trim();
        int endNl = invLine.indexOf('\n');
        if (endNl >= 0) invLine = invLine.substring(0, endNl).trim();

        if (!invLine.isEmpty() && !invLine.equalsIgnoreCase("inchangé") && !invLine.equalsIgnoreCase("inchange")) {
            for (String item : invLine.split("[,;]")) {
                String t = item.trim();
                if (!t.isEmpty() && !inventory.contains(t)) {
                    inventory.add(t);
                }
            }
            inventoryList.setItems(toArray(inventory));
        }
        return generated.substring(0, idx).trim();
    }

    private void handleUserInput() {
        if (generating) return;
        String userInput = userInputField.getText().trim();
        if (userInput.isEmpty()) return;

        detectHeroClass(userInput);

        storyTextArea.appendText("\n\n> " + userInput + "\n");
        userInputField.setText("");
        setGenerating(true);
        storyTextArea.appendText("\n[Le maître du donjon réfléchit...]\n");
        requestScrollToBottom();
        saveStory();

        final String input = userInput;
        new Thread(() -> {
            try {
                String generated = mistralClient.generateStory(input, 400);
                Gdx.app.log("DialogScreen", "Réponse reçue : " + generated.length() + " caractères.");
                Gdx.app.postRunnable(() -> {
                    replaceThinking();
                    String storyPart = extractInventory(generated);
                    storyTextArea.appendText("\n" + storyPart + "\n");
                    requestScrollToBottom();
                    setGenerating(false);
                    saveStory();
                    Gdx.app.log("DialogScreen", "Réponse ajoutée à l'UI et sauvegardée.");
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : e.toString();
                if (msg.length() > 400) msg = msg.substring(0, 400) + "...";
                final String errorMsg = msg;
                Gdx.app.postRunnable(() -> {
                    replaceThinking();
                    storyTextArea.appendText("\n[Erreur IA : " + errorMsg + "]\n");
                    requestScrollToBottom();
                    setGenerating(false);
                    saveStory();
                });
                Gdx.app.error("DialogScreen", "Erreur API IA", e);
            }
        }).start();
    }

    private void replaceThinking() {
        String text = storyTextArea.getText().replace("\n[Le maître du donjon réfléchit...]\n", "");
        storyTextArea.setText(text);
    }

    private void setGenerating(boolean on) {
        this.generating = on;
        submitButton.setDisabled(on);
        userInputField.setDisabled(on);
    }

    private void saveStory() {
        try {
            Files.writeString(SAVE_FILE, storyTextArea.getText());
        } catch (IOException e) {
            Gdx.app.error("DialogScreen", "Impossible de sauvegarder la partie", e);
        }
    }

    private String loadSave() {
        try {
            if (Files.exists(SAVE_FILE)) return Files.readString(SAVE_FILE);
        } catch (IOException e) {
            Gdx.app.error("DialogScreen", "Impossible de charger la sauvegarde", e);
        }
        return null;
    }

    @Override
    public void render(float delta) {
        Gdx.gl.glClearColor(BACKGROUND_COLOR.r, BACKGROUND_COLOR.g, BACKGROUND_COLOR.b, BACKGROUND_COLOR.a);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        stage.act(delta);
        if (scrollToEnd) {
            scrollToEnd = false;
            applyScrollToBottom();
        }
        stage.draw();
    }

    @Override
    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(stage);
        requestScrollToBottom();
    }

    @Override public void hide() {}
    @Override public void pause() {}
    @Override public void resume() {}

    @Override
    public void dispose() {
        stage.dispose();
        skin.dispose();
    }
}
