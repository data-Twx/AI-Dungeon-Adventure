package com.mygdx.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import com.mygdx.game.utils.GeminiImageGenerator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DialogScreen implements Screen {
    private static final Path SAVE_FILE = Path.of("save_story.txt");
    private static final Color BACKGROUND_COLOR = new Color(0.08f, 0.08f, 0.12f, 1f);
    private static final Pattern CHOICE_LINE = Pattern.compile("^\\s*(?:\\d+[.)]|[-*•])\\s+(.+?)\\s*$");

    private final Stage stage;
    private final Skin skin;
    private final MainGame game;
    private final TextArea storyTextArea;
    private final ScrollPane storyScrollPane;
    private final Table choicePanel;
    private final TextField userInputField;
    private final TextButton actionsButton;
    private final TextButton submitButton;
    private final Label backendLabel;
    private final MistralClient mistralClient;
    private final ArrayList<String> inventory = new ArrayList<>();
    private final ArrayList<String> availableChoices = new ArrayList<>();
    private final Table inventoryItemsTable;
    private final Image sceneImage;
    private Texture sceneTexture;
    private Table contextMenu;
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
        storyTextArea.setCursorPosition(initialText.length());
        storyTextArea.setTouchable(Touchable.disabled);

        this.storyScrollPane = new ScrollPane(storyTextArea, skin);
        storyScrollPane.setFlickScroll(true);
        storyScrollPane.setFadeScrollBars(false);
        storyScrollPane.setScrollingDisabled(false, false);
        storyScrollPane.setOverscroll(false, false);
        this.choicePanel = new Table();
        choicePanel.setVisible(false);

        this.userInputField = new TextField("", skin);
        userInputField.setMessageText("Entrez votre choix ou une action... (Entrée pour envoyer)");

        this.actionsButton = new TextButton("Actions", skin);
        actionsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                Vector2 menuPosition = actionsButton.localToStageCoordinates(
                        new Vector2(actionsButton.getWidth() / 2f, actionsButton.getHeight()));
                showContextMenu(menuPosition.x, menuPosition.y);
            }
        });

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
                storyTextArea.setText("Nouvelle partie ! Décrivez votre héros ou la scène de départ...");
                clearChoices();
                inventory.clear();
                refreshInventory();
                clearSceneImage();
                saveStory();
                requestScrollToBottom();
            }
        });

        stage.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ESCAPE && contextMenu != null) {
                    dismissContextMenu();
                    return true;
                }
                if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) {
                    handleUserInput();
                    return true;
                }
                return false;
            }

            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                if (button == Input.Buttons.RIGHT
                        && (contextMenu == null || !contextMenu.isAscendantOf(event.getTarget()))) {
                    showContextMenu(event.getStageX(), event.getStageY());
                    event.stop();
                    return true;
                }
                if (contextMenu != null && !contextMenu.isAscendantOf(event.getTarget())) {
                    dismissContextMenu();
                }
                return false;
            }
        });

        this.backendLabel = new Label(mistralClient.getBackendLabel(), skin);
        backendLabel.setColor(new Color(0.55f, 0.85f, 0.55f, 1f));

        this.inventoryItemsTable = new Table();
        ScrollPane inventoryScroll = new ScrollPane(inventoryItemsTable, skin);
        inventoryScroll.setFadeScrollBars(false);
        inventoryScroll.setScrollingDisabled(true, false);

        // Image de la scène courante (générée via Gemini/Imagen)
        this.sceneImage = new Image();
        sceneImage.setScaling(com.badlogic.gdx.utils.Scaling.fit);

        Table table = new Table();
        table.setFillParent(true);
        table.center();
        table.add(new Label("Histoire Interactive", skin, "title")).colspan(4).padBottom(10).row();
        table.add(backendLabel).colspan(4).padBottom(15).row();
        table.add(sceneImage).width(720).height(270).padBottom(10).row();
        Table storyColumn = new Table();
        storyColumn.add(storyScrollPane).width(720).height(220).row();
        storyColumn.add(choicePanel).width(720).padTop(6).fillX().row();
        table.add(storyColumn).padRight(15).padBottom(20);
        Table side = new Table();
        side.add(new Label("Inventaire", skin, "title")).padBottom(5).row();
        Label inventoryHint = new Label("Clique sur un objet pour choisir de l'utiliser.", skin);
        inventoryHint.setWrap(true);
        side.add(inventoryHint).width(250).padBottom(8).row();
        side.add(inventoryScroll).width(250).height(260);
        table.add(side).colspan(3).padBottom(20).row();
        table.add(userInputField).width(760).height(56).padRight(10);
        table.add(actionsButton).width(145).height(56).padRight(10);
        table.add(submitButton).width(145).height(56).padRight(10);
        table.add(resetButton).width(180).height(56);

        stage.addActor(table);
        Gdx.input.setInputProcessor(stage);

        updateDefaultInventory();
    }

    private void updateDefaultInventory() {
        String heroClass = game.getHeroClass();
        if (heroClass != null) {
            String starterItem;
            switch (heroClass.toLowerCase()) {
                case "guerrier":
                    starterItem = "Épée du guerrier";
                    break;
                case "sorcier":
                    starterItem = "Sceptre du sorcier";
                    break;
                case "druide":
                    starterItem = "Bâton du druide";
                    break;
                case "nain":
                    starterItem = "Hache du nain";
                    break;
                case "voleur":
                    starterItem = "Dagues du voleur";
                    break;
                case "archer":
                    starterItem = "Arc de l'archer";
                    break;
                case "prêtre":
                    starterItem = "Bâton sacré du prêtre";
                    break;
                default:
                    starterItem = "Arme par défaut";
            }
            if (!inventory.contains(starterItem)) {
                inventory.add(starterItem);
            }
        }
        refreshInventory();
    }

    private void refreshInventory() {
        inventoryItemsTable.clearChildren();
        if (inventory.isEmpty()) {
            inventoryItemsTable.add(new Label("Aucun objet pour le moment.", skin))
                    .width(240).left().padTop(8);
            return;
        }
        for (String item : inventory) {
            TextButton itemButton = new TextButton("Utiliser : " + item, skin);
            itemButton.getLabel().setWrap(true);
            itemButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    if (generating) return;
                    userInputField.setText("J'utilise " + item + " dans cette situation.");
                    handleUserInput();
                }
            });
            inventoryItemsTable.add(itemButton).width(240).height(44).fillX().padBottom(5).row();
        }
    }

    private void showContextMenu(float stageX, float stageY) {
        if (generating) return;
        dismissContextMenu();

        contextMenu = new Table();
        contextMenu.setBackground(skin.newDrawable("white", new Color(0.10f, 0.10f, 0.14f, 0.98f)));
        contextMenu.pad(12);
        contextMenu.add(new Label("À toi de jouer !", skin, "title")).left().padBottom(8).row();

        if (availableChoices.isEmpty()) {
            Label hint = new Label("Envoie une action pour recevoir les choix du maître du jeu.", skin);
            hint.setWrap(true);
            contextMenu.add(hint).width(300).left().padBottom(8).row();
        } else {
            contextMenu.add(new Label("Choix du maître du jeu", skin)).left().padBottom(6).row();
            for (String choice : availableChoices) {
                addContextChoice(contextMenu, choice);
            }
            contextMenu.add(new Label("Ou tente une autre action", skin)).left().padTop(4).padBottom(6).row();
        }

        addContextAction(contextMenu, "Observer les alentours", "J'observe attentivement les alentours.");
        addContextAction(contextMenu, "Explorer plus loin", "J'explore les environs avec prudence.");
        addContextAction(contextMenu, "Parler à quelqu'un", "Je cherche quelqu'un à qui parler.");
        addContextAction(contextMenu, "Consulter l'inventaire", "Je vérifie ce que je possède.");

        Label hint = new Label("Clic droit · Échap pour fermer", skin);
        contextMenu.add(hint).left().padTop(7);

        contextMenu.pack();
        float x = Math.max(0, Math.min(stageX, stage.getViewport().getWorldWidth() - contextMenu.getWidth()));
        float y = Math.max(0, Math.min(stageY, stage.getViewport().getWorldHeight() - contextMenu.getHeight()));
        contextMenu.setPosition(x, y);
        stage.addActor(contextMenu);
    }

    private void addContextAction(Table menu, String label, String prompt) {
        TextButton action = new TextButton(label, skin);
        action.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                userInputField.setText(prompt);
                userInputField.setCursorPosition(prompt.length());
                stage.setKeyboardFocus(userInputField);
                dismissContextMenu();
            }
        });
        menu.add(action).width(260).height(36).fillX().padBottom(4).row();
    }

    private void addContextChoice(Table menu, String choice) {
        TextButton action = new TextButton(choice, skin);
        action.getLabel().setWrap(true);
        action.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (generating) return;
                userInputField.setText(choice);
                dismissContextMenu();
                handleUserInput();
            }
        });
        menu.add(action).width(420).height(56).fillX().padBottom(5).row();
    }

    private void dismissContextMenu() {
        if (contextMenu != null) {
            contextMenu.remove();
            contextMenu = null;
        }
    }

    private void updateChoices(List<String> choices) {
        availableChoices.clear();
        availableChoices.addAll(choices);
        choicePanel.clearChildren();
        if (choices.isEmpty()) {
            choicePanel.setVisible(false);
            return;
        }

        choicePanel.setVisible(true);
        choicePanel.add(new Label("Choisis la suite de ton aventure :", skin, "title"))
                .left().padBottom(5).row();
        for (String choice : choices) {
            TextButton button = new TextButton(choice, skin);
            button.getLabel().setWrap(true);
            button.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    if (generating) return;
                    userInputField.setText(choice);
                    handleUserInput();
                }
            });
            choicePanel.add(button).width(720).height(42).fillX().padBottom(4).row();
        }
    }

    private void clearChoices() {
        availableChoices.clear();
        choicePanel.clearChildren();
        choicePanel.setVisible(false);
    }

    private static Skin buildSkin() {
        Skin skin = new Skin();
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        skin.add("white", new Texture(pixmap));
        pixmap.dispose();

        // Charger les fonts depuis le classpath interne sous fonts/
        FreeTypeFontParameter param = new FreeTypeFontParameter();
        param.size = 16;
        param.characters = FreeTypeFontGenerator.DEFAULT_CHARS;
        FreeTypeFontGenerator generator = new FreeTypeFontGenerator(Gdx.files.internal("fonts/Roboto-Regular.ttf"));
        BitmapFont font = generator.generateFont(param); // Taille pour le texte narratif
        generator.dispose();

        FreeTypeFontParameter paramPixel = new FreeTypeFontParameter();
        paramPixel.size = 12;
        paramPixel.characters = FreeTypeFontGenerator.DEFAULT_CHARS;
        FreeTypeFontGenerator generatorPixel = new FreeTypeFontGenerator(Gdx.files.internal("fonts/PressStart2P.ttf"));
        BitmapFont pixelFont = generatorPixel.generateFont(paramPixel); // Taille pour l'UI
        generatorPixel.dispose();

        // Styles pour le texte narratif
        Label.LabelStyle labelStyle = new Label.LabelStyle(font, Color.WHITE);
        skin.add("default", labelStyle);
        skin.add("title", new Label.LabelStyle(font, new Color(0.95f, 0.85f, 0.45f, 1f)));

        // Styles pour les boutons et champs de texte
        TextButton.TextButtonStyle textButtonStyle = new TextButton.TextButtonStyle(
            skin.newDrawable("white", new Color(0.28f, 0.28f, 0.36f, 1f)),
            skin.newDrawable("white", new Color(0.16f, 0.16f, 0.22f, 1f)),
            skin.newDrawable("white", new Color(0.28f, 0.28f, 0.36f, 1f)),
            pixelFont
        );
        textButtonStyle.fontColor = Color.WHITE;
        skin.add("default", textButtonStyle);

        TextField.TextFieldStyle textFieldStyle = new TextField.TextFieldStyle(
            pixelFont, Color.WHITE,
            skin.newDrawable("white", Color.WHITE),
            skin.newDrawable("white", new Color(0.30f, 0.50f, 0.85f, 0.6f)),
            skin.newDrawable("white", new Color(0.13f, 0.13f, 0.18f, 1f))
        );
        skin.add("default", textFieldStyle);

        // Style pour la liste d'inventaire
        com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle listStyle =
            new com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle(pixelFont, Color.WHITE, Color.WHITE,
                skin.newDrawable("white", new Color(0.25f, 0.35f, 0.55f, 0.8f))
            );
        listStyle.background = skin.newDrawable("white", new Color(0.10f, 0.10f, 0.14f, 0.9f));
        skin.add("default", listStyle);

        // Style pour le ScrollPane
        ScrollPane.ScrollPaneStyle scrollPaneStyle = new ScrollPane.ScrollPaneStyle(
            skin.newDrawable("white", new Color(0.10f, 0.10f, 0.14f, 0.9f)),
            skin.newDrawable("white", new Color(0.40f, 0.40f, 0.50f, 1f)),
            skin.newDrawable("white", new Color(0.40f, 0.40f, 0.50f, 1f)),
            skin.newDrawable("white", new Color(0.20f, 0.20f, 0.26f, 1f)),
            skin.newDrawable("white", new Color(0.20f, 0.20f, 0.26f, 1f))
        );
        skin.add("default", scrollPaneStyle);

        return skin;
    }

    private void requestScrollToBottom() {
        this.scrollToEnd = true;
    }

    private void applyScrollToBottom() {
        storyScrollPane.layout();
        storyScrollPane.setScrollY(storyScrollPane.getMaxY());
    }

    private String extractInventory(String generated) {
        String marker = "INVENTAIRE:";
        int idx = generated.toUpperCase(Locale.ROOT).lastIndexOf(marker);
        if (idx < 0) return generated;

        String invLine = generated.substring(idx + marker.length()).trim();
        int endNl = invLine.indexOf('\n');
        if (endNl >= 0) invLine = invLine.substring(0, endNl).trim();

        List<String> updatedInventory = parseInventoryItems(invLine, inventory);
        inventory.clear();
        inventory.addAll(updatedInventory);
        refreshInventory();
        return generated.substring(0, idx).trim();
    }

    static List<String> parseInventoryItems(String inventoryLine, List<String> currentInventory) {
        String trimmedLine = inventoryLine.trim();
        if (trimmedLine.isEmpty() || trimmedLine.equalsIgnoreCase("inchangé")) {
            return new ArrayList<>(currentInventory);
        }

        List<String> items = new ArrayList<>();
        for (String item : trimmedLine.split(",")) {
            String trimmedItem = item.trim();
            if (!trimmedItem.isEmpty()) {
                items.add(trimmedItem);
            }
        }
        return items;
    }

    static List<String> parseChoices(String generated) {
        return findTrailingChoices(generated).choices;
    }

    static String removeTrailingChoices(String generated) {
        ChoiceBlock block = findTrailingChoices(generated);
        return block.choices.isEmpty() ? generated : generated.substring(0, block.start).stripTrailing();
    }

    private static ChoiceBlock findTrailingChoices(String generated) {
        int end = generated.length();
        while (end > 0 && Character.isWhitespace(generated.charAt(end - 1))) {
            end--;
        }

        int lineEnd = end;
        int start = end;
        List<String> choices = new ArrayList<>();
        while (lineEnd > 0) {
            int lineStart = generated.lastIndexOf('\n', lineEnd - 1) + 1;
            Matcher matcher = CHOICE_LINE.matcher(generated.substring(lineStart, lineEnd).trim());
            if (!matcher.matches()) {
                break;
            }
            choices.add(0, matcher.group(1).trim().replace("**", ""));
            start = lineStart;
            lineEnd = lineStart - 1;
        }

        if (choices.size() < 2 || choices.size() > 3) {
            return new ChoiceBlock(generated.length(), List.of());
        }
        return new ChoiceBlock(start, choices);
    }

    private static final class ChoiceBlock {
        private final int start;
        private final List<String> choices;

        private ChoiceBlock(int start, List<String> choices) {
            this.start = start;
            this.choices = choices;
        }
    }

    /**
     * Construit un prompt d'image à partir du dernier passage de l'histoire
     * et lance la génération en arrière-plan (cache local inclus).
     */
    private void updateSceneImage(String storyPart) {
        if (storyPart == null || storyPart.length() < 20) return;
        // On prend un extrait du texte pour le prompt (max ~300 caractères)
        String excerpt = storyPart.length() > 300 ? storyPart.substring(0, 300) : storyPart;
        String prompt = "Illustration de scène de jeu de rôle fantasy : " + excerpt
                + ". Style dark fantasy, peinture numérique, éclairage dramatique, 16:9";
        String outputPath = "scenes/scene_" + Math.abs(excerpt.hashCode()) + ".png";

        new Thread(() -> {
            com.badlogic.gdx.files.FileHandle img = GeminiImageGenerator.getOrGenerateImage(prompt, outputPath);
            if (img == null) return;
            Gdx.app.postRunnable(() -> {
                try {
                    Texture tex = new Texture(img);
                    setSceneTexture(tex);
                } catch (Exception e) {
                    Gdx.app.error("DialogScreen", "Impossible d'afficher l'image générée", e);
                }
            });
        }).start();
    }

    private void setSceneTexture(Texture tex) {
        if (sceneTexture != null) sceneTexture.dispose();
        sceneTexture = tex;
        sceneImage.setDrawable(new com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable(tex));
    }

    private void clearSceneImage() {
        if (sceneTexture != null) {
            sceneTexture.dispose();
            sceneTexture = null;
        }
        sceneImage.setDrawable(null);
    }

    private void handleUserInput() {
        if (generating) return;
        String userInput = userInputField.getText().trim();
        if (userInput.isEmpty()) return;

        String heroClassDetected = detectHeroClass(userInput);
        if (heroClassDetected != null) {
            game.setHeroClass(heroClassDetected);
            updateDefaultInventory();
        }

        storyTextArea.appendText("\n\n> " + userInput + "\n");
        clearChoices();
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
                    List<String> choices = parseChoices(storyPart);
                    String narrative = removeTrailingChoices(storyPart);
                    storyTextArea.appendText("\n" + narrative + "\n");
                    updateChoices(choices);
                    requestScrollToBottom();
                    setGenerating(false);
                    saveStory();
                    updateSceneImage(narrative);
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

    /**
     * Détecte la classe du héros dans la saisie du joueur (ex: "mon héros est un sorcier").
     */
    private String detectHeroClass(String input) {
        String lower = input.toLowerCase();
        if (lower.contains("guerrier")) return "guerrier";
        if (lower.contains("sorcier")) return "sorcier";
        if (lower.contains("druide")) return "druide";
        if (lower.contains("nain")) return "nain";
        if (lower.contains("voleur")) return "voleur";
        if (lower.contains("archer")) return "archer";
        if (lower.contains("prêtre") || lower.contains("pretre")) return "prêtre";
        return null;
    }

    private void replaceThinking() {
        String text = storyTextArea.getText().replace("\n[Le maître du donjon réfléchit...]\n", "");
        storyTextArea.setText(text);
    }

    private void setGenerating(boolean on) {
        this.generating = on;
        submitButton.setDisabled(on);
        actionsButton.setDisabled(on);
        userInputField.setDisabled(on);
        if (on) {
            dismissContextMenu();
        }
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
        clearSceneImage();
    }
}
