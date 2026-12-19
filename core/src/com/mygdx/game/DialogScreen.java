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
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import com.mygdx.game.utils.OpenAIImageGenerator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DialogScreen implements Screen {
    private static final Path SAVE_FILE = Path.of("save_story.txt");
    private static final int SAVE_FORMAT_VERSION = 1;
    private static final Color BACKGROUND_COLOR = new Color(0.08f, 0.08f, 0.12f, 1f);
    private static final Pattern CHOICE_LINE = Pattern.compile("^\\s*(?:\\d+[.)]|[-*•])\\s+(.+?)\\s*$");
    private static final Pattern SCENE_ID_LINE = Pattern.compile("(?im)^\\s*SCENE_ID\\s*:\\s*(.*?)\\s*$");
    private static final Pattern COMBAT_ID_LINE = Pattern.compile("(?im)^\\s*COMBAT_ID\\s*:\\s*(.*?)\\s*$");
    private static final Pattern COMBAT_FRAME_LINE = Pattern.compile("(?im)^\\s*COMBAT_FRAME\\s*:\\s*(.*?)\\s*$");
    private static final Pattern BOSS_SIZE_LINE = Pattern.compile("(?im)^\\s*BOSS_SIZE\\s*:\\s*(.*?)\\s*$");
    private static final Pattern SPECIAL_ITEM_LINE = Pattern.compile("(?im)^\\s*SPECIAL_ITEM\\s*:\\s*(.*?)\\s*$");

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
    private final Cell<Image> sceneImageCell;
    private final ExecutorService storyWorker = newDaemonExecutor("story-generator");
    private final ExecutorService imageWorker = newDaemonExecutor("scene-image-generator");
    private Texture sceneTexture;
    private Table contextMenu;
    private boolean generating = false;
    private boolean scrollToEnd = false;
    private volatile boolean disposed;
    private volatile long sceneImageRequest;
    private String currentImageKey;
    private String pendingImageKey;
    private String currentSceneImagePath;
    private final Set<String> failedImageKeys = new HashSet<>();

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
                game.setHeroClass(null);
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

        this.backendLabel = new Label(
                mistralClient.getBackendLabel() + " · Images : Gemini Nano Banana si configuré (extrait transmis)",
                skin);
        backendLabel.setColor(new Color(0.55f, 0.85f, 0.55f, 1f));

        this.inventoryItemsTable = new Table();
        ScrollPane inventoryScroll = new ScrollPane(inventoryItemsTable, skin);
        inventoryScroll.setFadeScrollBars(false);
        inventoryScroll.setScrollingDisabled(true, false);

        // Image de la scène courante (générée via Gemini Nano Banana)
        this.sceneImage = new Image();
        sceneImage.setScaling(com.badlogic.gdx.utils.Scaling.fit);
        sceneImage.setAlign(Align.center);

        Table table = new Table();
        table.setFillParent(true);
        table.center();
        table.add(new Label("Histoire Interactive", skin, "title")).colspan(4).padBottom(10).row();
        table.add(backendLabel).colspan(4).padBottom(15).row();
        sceneImageCell = table.add(sceneImage).colspan(4).center().padBottom(10);
        updateSceneImageLayout(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        sceneImageCell.row();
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
        restoreLastUsedSceneImage();
        if (!availableChoices.isEmpty()) {
            updateChoices(new ArrayList<>(availableChoices));
        }
    }

    private static ExecutorService newDaemonExecutor(String threadName) {
        return Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, threadName);
            thread.setDaemon(true);
            return thread;
        });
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

        FreeTypeFontParameter paramPixel = new FreeTypeFontParameter();
        paramPixel.size = 12;
        paramPixel.characters = FreeTypeFontGenerator.DEFAULT_CHARS;
        FreeTypeFontGenerator generatorPixel = new FreeTypeFontGenerator(Gdx.files.internal("fonts/PressStart2P.ttf"));
        BitmapFont pixelFont = generatorPixel.generateFont(paramPixel);
        generatorPixel.dispose();

        Label.LabelStyle labelStyle = new Label.LabelStyle(pixelFont, Color.WHITE);
        skin.add("default", labelStyle);
        skin.add("title", new Label.LabelStyle(pixelFont, new Color(0.95f, 0.85f, 0.45f, 1f)));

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
    private void updateSceneImage(String storyPart, String sceneId, String combatId, String frame) {
        if (sceneId == null || sceneId.isBlank()) {
            Gdx.app.log("DialogScreen", "SCENE_ID absent : décor conservé, aucun appel API.");
            return;
        }
        String imageKey = combatId == null ? "scene_" + sceneId
                : "combat_" + combatId + "_frame_" + frame;
        if (imageKey.equals(currentImageKey) || imageKey.equals(pendingImageKey)) return;

        String outputPath = sceneImagePath(sceneId, combatId, frame);
        long requestId = ++sceneImageRequest;
        com.badlogic.gdx.files.FileHandle cached = Gdx.files.local(outputPath);
        if (cached.exists()) {
            pendingImageKey = null;
            try {
                setSceneTexture(new Texture(cached));
                currentImageKey = imageKey;
                currentSceneImagePath = outputPath;
                saveStory();
                Gdx.app.log("DialogScreen", "Image rechargée depuis le cache : " + imageKey);
            } catch (RuntimeException e) {
                failedImageKeys.add(imageKey);
                Gdx.app.error("DialogScreen", "Impossible de charger l'image en cache", e);
            }
            return;
        }
        if (failedImageKeys.contains(imageKey)) return;

        String excerpt = storyPart == null ? "" : storyPart.substring(0, Math.min(storyPart.length(), 300));
        String prompt = buildSceneImagePrompt(sceneId, combatId, frame, excerpt);
        pendingImageKey = imageKey;

        imageWorker.submit(() -> {
            if (disposed || requestId != sceneImageRequest) return;
            com.badlogic.gdx.files.FileHandle imageFile;
            try {
                if (combatId != null && "2".equals(frame)) {
                    String openingPath = sceneImagePath(sceneId, combatId, "1");
                    com.badlogic.gdx.files.FileHandle openingImage = Gdx.files.local(openingPath);
                    if (!openingImage.exists()) {
                        if (requestId != sceneImageRequest) return;
                        openingImage = OpenAIImageGenerator.generateImage(
                                buildSceneImagePrompt(sceneId, combatId, "1", ""), openingPath);
                    }
                    if (openingImage == null) {
                        Gdx.app.postRunnable(() -> {
                            if (requestId == sceneImageRequest && imageKey.equals(pendingImageKey)) {
                                pendingImageKey = null;
                                failedImageKeys.add(imageKey);
                                failedImageKeys.add("combat_" + combatId + "_frame_1");
                            }
                        });
                        return;
                    }
                    if (requestId != sceneImageRequest) return;
                }
                com.badlogic.gdx.files.FileHandle diskCache = Gdx.files.local(outputPath);
                imageFile = diskCache.exists() ? diskCache : OpenAIImageGenerator.generateImage(prompt, outputPath);
            } catch (RuntimeException e) {
                Gdx.app.error("DialogScreen", "Impossible de générer l'image du décor", e);
                imageFile = null;
            }

            if (imageFile == null || disposed) {
                Gdx.app.postRunnable(() -> {
                    if (requestId == sceneImageRequest && imageKey.equals(pendingImageKey)) {
                        pendingImageKey = null;
                        failedImageKeys.add(imageKey); // pas de nouvelle tentative automatique pour cette image
                    }
                });
                return;
            }

            final com.badlogic.gdx.files.FileHandle resolvedImageFile = imageFile;
            Gdx.app.postRunnable(() -> {
                if (disposed || requestId != sceneImageRequest || !imageKey.equals(pendingImageKey)) return;
                try {
                    setSceneTexture(new Texture(resolvedImageFile));
                    currentImageKey = imageKey;
                    currentSceneImagePath = outputPath;
                    pendingImageKey = null;
                    saveStory();
                } catch (RuntimeException e) {
                    pendingImageKey = null;
                    failedImageKeys.add(imageKey);
                    Gdx.app.error("DialogScreen", "Impossible d'afficher l'image générée", e);
                }
            });
        });
    }

    private static String buildSceneImagePrompt(String sceneId, String combatId, String frame, String excerpt) {
        if (combatId == null) {
            return "Illustration du décor fantasy permanent « " + sceneId.replace('_', ' ') + " ». "
                    + "Montre le lieu et son architecture, sans représenter une action ponctuelle. "
                    + "Style dark fantasy, peinture numérique, éclairage dramatique, format 16:9. " + excerpt;
        }
        if ("1".equals(frame)) {
            return "Illustration de référence du combat « " + combatId.replace('_', ' ') + " » dans « "
                    + sceneId.replace('_', ' ') + " ». Montre le monstre et le décor, sans figer une attaque. "
                    + "Style dark fantasy, peinture numérique, éclairage dramatique, format 16:9. " + excerpt;
        }
        return "Illustration d'action fantasy, image 2 du combat « " + combatId.replace('_', ' ') + " » dans « "
                + sceneId.replace('_', ' ') + " ». Représente le moment d'attaque décrit, sans modifier le décor. "
                + "Style dark fantasy, peinture numérique, éclairage dramatique, format 16:9. " + excerpt;
    }

    private static SceneMarker extractSceneMarker(String generated) {
        Matcher sceneMatcher = SCENE_ID_LINE.matcher(generated);
        Matcher combatMatcher = COMBAT_ID_LINE.matcher(generated);
        Matcher frameMatcher = COMBAT_FRAME_LINE.matcher(generated);
        Matcher bossMatcher = BOSS_SIZE_LINE.matcher(generated);
        Matcher itemMatcher = SPECIAL_ITEM_LINE.matcher(generated);
        String sceneId = sceneMatcher.find() ? normalizeSceneId(sceneMatcher.group(1)) : null;
        String combatId = combatMatcher.find() ? normalizeSceneId(combatMatcher.group(1)) : null;
        String combatFrame = frameMatcher.find() ? normalizeSceneId(frameMatcher.group(1)) : "1";
        String bossSize = bossMatcher.find() ? normalizeSceneId(bossMatcher.group(1)) : null;
        String specialItem = itemMatcher.find() ? normalizeSceneId(itemMatcher.group(1)) : null;
        if ("aucun".equals(combatId) || "aucun_combat".equals(combatId) || "none".equals(combatId)) {
            combatId = null;
        }
        if ("aucun".equals(combatFrame) || "none".equals(combatFrame)) combatFrame = "1";
        if ("aucun".equals(specialItem) || "none".equals(specialItem)) specialItem = null;
        String narrative = SCENE_ID_LINE.matcher(generated).replaceAll("");
        narrative = COMBAT_ID_LINE.matcher(narrative).replaceAll("");
        narrative = COMBAT_FRAME_LINE.matcher(narrative).replaceAll("");
        narrative = BOSS_SIZE_LINE.matcher(narrative).replaceAll("");
        narrative = SPECIAL_ITEM_LINE.matcher(narrative).replaceAll("").stripTrailing();
        return new SceneMarker(sceneId, combatId, combatFrame, "colossal".equals(bossSize), specialItem, narrative);
    }

    private static String normalizeSceneId(String rawId) {
        String normalized = Normalizer.normalize(rawId, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (normalized.length() > 64) normalized = normalized.substring(0, 64).replaceAll("_+$", "");
        return normalized.isEmpty() ? null : normalized;
    }

    private static String sceneImagePath(String sceneId, String combatId, String frame) {
        return combatId == null
                ? "scenes/openai_scene_" + sceneId + ".png"
                : "scenes/openai_combat_" + combatId + "_frame_" + frame + ".png";
    }

    private int countCombatExchanges(String combatId) {
        if (combatId == null) return 0;
        int exchanges = 0;
        JSONArray history = mistralClient.exportHistory();
        for (int i = 0; i < history.length(); i++) {
            JSONObject message = history.optJSONObject(i);
            if (message == null || !"assistant".equals(message.optString("role"))) continue;
            SceneMarker marker = extractSceneMarker(message.optString("content", ""));
            if (combatId.equals(marker.combatId)) exchanges++;
        }
        return exchanges;
    }

    private static boolean isThreeStarInventoryUse(String specialItem, String userInput, List<String> inventory) {
        if (specialItem == null || userInput == null) return false;
        String normalizedInput = normalizeSceneId(userInput);
        for (String item : inventory) {
            if (!item.contains("★★★")) continue;
            String itemId = normalizeSceneId(item.replace("★", "").replace("☆", ""));
            if (!specialItem.equals(itemId)) continue;
            for (String token : itemId.split("_")) {
                if (token.length() < 4 || "artefact".equals(token) || "objet".equals(token)
                        || "relique".equals(token) || "sort".equals(token) || "magique".equals(token)) continue;
                if (normalizedInput.contains(token)) return true;
            }
        }
        return false;
    }

    private void restoreLastUsedSceneImage() {
        if (currentSceneImagePath != null) {
            com.badlogic.gdx.files.FileHandle savedImage = Gdx.files.local(currentSceneImagePath);
            if (savedImage.exists()) {
                try {
                    setSceneTexture(new Texture(savedImage));
                    currentImageKey = "saved_" + savedImage.name();
                    Gdx.app.log("DialogScreen", "Dernière image sauvegardée restaurée.");
                    return;
                } catch (RuntimeException e) {
                    Gdx.app.error("DialogScreen", "Impossible de restaurer l'image sauvegardée", e);
                }
            }
        }
        JSONArray history = mistralClient.exportHistory();
        for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject message = history.optJSONObject(i);
            if (message == null || !"assistant".equals(message.optString("role"))) continue;

            SceneMarker marker = extractSceneMarker(message.optString("content", ""));
            if (marker.id == null) continue;
            String frame = marker.combatId == null ? "1" : marker.combatFrame;
            com.badlogic.gdx.files.FileHandle cached = Gdx.files.local(sceneImagePath(marker.id, marker.combatId, frame));
            if (!cached.exists() && "2".equals(frame)) {
                frame = "1";
                cached = Gdx.files.local(sceneImagePath(marker.id, marker.combatId, frame));
            }
            if (!cached.exists()) break;
            try {
                setSceneTexture(new Texture(cached));
                currentSceneImagePath = cached.path();
                currentImageKey = marker.combatId == null ? "scene_" + marker.id
                        : "combat_" + marker.combatId + "_frame_" + frame;
                Gdx.app.log("DialogScreen", "Dernière image restaurée : " + currentImageKey);
            } catch (RuntimeException e) {
                Gdx.app.error("DialogScreen", "Impossible de restaurer le dernier décor", e);
            }
            return;
        }
        restoreLegacySceneImageFromStory();
    }

    private void restoreLegacySceneImageFromStory() {
        String story = storyTextArea.getText();
        int turnStart = story.lastIndexOf("\n> ");
        if (turnStart < 0) {
            restoreMostRecentCachedImage();
            return;
        }
        String lastTurn = story.substring(turnStart + 1);
        int promptEnd = lastTurn.indexOf('\n');
        if (promptEnd < 0 || promptEnd == lastTurn.length() - 1) {
            restoreMostRecentCachedImage();
            return;
        }

        String narrative = removeTrailingChoices(lastTurn.substring(promptEnd + 1));
        if (narrative.length() < 20) {
            restoreMostRecentCachedImage();
            return;
        }
        String excerpt = narrative.substring(0, Math.min(narrative.length(), 300));
        String hash = String.valueOf(Math.abs(excerpt.hashCode()));
        String[] oldPaths = {"scenes/openai_scene_" + hash + ".png", "scenes/scene_" + hash + ".png"};
        for (String path : oldPaths) {
            com.badlogic.gdx.files.FileHandle cached = Gdx.files.local(path);
            if (!cached.exists()) continue;
            try {
                setSceneTexture(new Texture(cached));
                currentImageKey = "legacy_" + hash;
                currentSceneImagePath = path;
                Gdx.app.log("DialogScreen", "Dernière image de scène restaurée depuis le cache historique.");
            } catch (RuntimeException e) {
                Gdx.app.error("DialogScreen", "Impossible de restaurer l'image historique", e);
            }
            return;
        }
        restoreMostRecentCachedImage();
    }

    private void restoreMostRecentCachedImage() {
        com.badlogic.gdx.files.FileHandle directory = Gdx.files.local("scenes");
        if (!directory.exists() || !directory.isDirectory()) return;
        com.badlogic.gdx.files.FileHandle latest = null;
        long latestTimestamp = Long.MIN_VALUE;
        for (com.badlogic.gdx.files.FileHandle file : directory.list()) {
            String name = file.name();
            if (file.isDirectory() || !name.toLowerCase(Locale.ROOT).endsWith(".png")) continue;
            if (!name.startsWith("openai_scene_") && !name.startsWith("openai_combat_") && !name.startsWith("scene_")) {
                continue;
            }
            long modified = file.lastModified();
            if (modified > latestTimestamp) {
                latest = file;
                latestTimestamp = modified;
            }
        }
        if (latest == null) return;
        try {
            setSceneTexture(new Texture(latest));
            currentImageKey = "cached_" + latest.name();
            currentSceneImagePath = latest.path();
            Gdx.app.log("DialogScreen", "Image la plus récente restaurée depuis le cache.");
        } catch (RuntimeException e) {
            Gdx.app.error("DialogScreen", "Impossible de restaurer la dernière image en cache", e);
        }
    }

    private static final class SceneMarker {
        private final String id;
        private final String combatId;
        private final String combatFrame;
        private final boolean colossalBoss;
        private final String specialItem;
        private final String narrative;

        private SceneMarker(String id, String combatId, String combatFrame, boolean colossalBoss,
                            String specialItem, String narrative) {
            this.id = id;
            this.combatId = combatId;
            this.combatFrame = combatFrame;
            this.colossalBoss = colossalBoss;
            this.specialItem = specialItem;
            this.narrative = narrative;
        }
    }

    private void setSceneTexture(Texture tex) {
        if (sceneTexture != null) sceneTexture.dispose();
        sceneTexture = tex;
        sceneImage.setDrawable(new com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable(tex));
    }

    private void clearSceneImage() {
        sceneImageRequest++;
        currentImageKey = null;
        pendingImageKey = null;
        currentSceneImagePath = null;
        if (sceneTexture != null) {
            sceneTexture.dispose();
            sceneTexture = null;
        }
        sceneImage.setDrawable(null);
    }

    private void handleUserInput() {
        if (generating || disposed) return;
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
        final List<String> inventoryBeforeTurn = new ArrayList<>(inventory);
        storyWorker.submit(() -> {
            try {
                String generated = mistralClient.generateStory(input, 550);
                Gdx.app.log("DialogScreen", "Réponse reçue : " + generated.length() + " caractères.");
                Gdx.app.postRunnable(() -> {
                    if (disposed) return;
                    replaceThinking();
                    SceneMarker sceneMarker = extractSceneMarker(generated);
                    String storyPart = extractInventory(sceneMarker.narrative);
                    List<String> choices = parseChoices(storyPart);
                    String narrative = removeTrailingChoices(storyPart);
                    storyTextArea.appendText("\n" + narrative + "\n");
                    updateChoices(choices);
                    requestScrollToBottom();
                    setGenerating(false);
                    saveStory();
                    boolean longColossalFight = sceneMarker.colossalBoss
                            && countCombatExchanges(sceneMarker.combatId) > 4;
                    boolean threeStarPower = sceneMarker.combatId != null
                            && isThreeStarInventoryUse(sceneMarker.specialItem, input, inventoryBeforeTurn);
                    boolean bonusAlreadyCached = sceneMarker.combatId != null
                            && Gdx.files.local(sceneImagePath(sceneMarker.id, sceneMarker.combatId, "2")).exists();
                    boolean useBonusFrame = "2".equals(sceneMarker.combatFrame)
                            && (longColossalFight || threeStarPower || bonusAlreadyCached);
                    updateSceneImage(narrative, sceneMarker.id, sceneMarker.combatId,
                            useBonusFrame ? "2" : "1");
                    Gdx.app.log("DialogScreen", "Réponse ajoutée à l'UI et sauvegardée.");
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : e.toString();
                if (msg.length() > 400) msg = msg.substring(0, 400) + "...";
                final String errorMsg = msg;
                Gdx.app.postRunnable(() -> {
                    if (disposed) return;
                    replaceThinking();
                    storyTextArea.appendText("\n[Erreur IA : " + errorMsg + "]\n");
                    requestScrollToBottom();
                    setGenerating(false);
                    saveStory();
                });
                Gdx.app.error("DialogScreen", "Erreur API IA", e);
            }
        });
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
            JSONObject state = new JSONObject()
                    .put("formatVersion", SAVE_FORMAT_VERSION)
                    .put("story", storyTextArea.getText())
                    .put("inventory", new JSONArray(inventory))
                    .put("choices", new JSONArray(availableChoices))
                    .put("history", mistralClient.exportHistory())
                    .put("heroClass", game.getHeroClass() == null ? JSONObject.NULL : game.getHeroClass())
                    .put("sceneImagePath", currentSceneImagePath == null ? JSONObject.NULL : currentSceneImagePath);
            Files.writeString(SAVE_FILE, state.toString(2));
        } catch (IOException e) {
            Gdx.app.error("DialogScreen", "Impossible de sauvegarder la partie", e);
        }
    }

    private String loadSave() {
        try {
            if (!Files.exists(SAVE_FILE)) return null;
            String saved = Files.readString(SAVE_FILE);
            if (saved.stripLeading().startsWith("{")) {
                try {
                    JSONObject state = new JSONObject(saved);
                    if (state.optInt("formatVersion", -1) == SAVE_FORMAT_VERSION) {
                        JSONArray savedInventory = state.optJSONArray("inventory");
                        restoreStringList(savedInventory, inventory);
                        JSONArray savedChoices = state.optJSONArray("choices");
                        restoreStringList(savedChoices, availableChoices);
                        JSONArray savedHistory = state.optJSONArray("history");
                        mistralClient.restoreHistory(savedHistory == null ? new JSONArray() : savedHistory);
                        String heroClass = state.isNull("heroClass") ? "" : state.optString("heroClass", "");
                        game.setHeroClass(heroClass.isBlank() ? null : heroClass);
                        String sceneImagePath = state.optString("sceneImagePath", "");
                        currentSceneImagePath = sceneImagePath.isBlank() ? null : sceneImagePath;
                        return state.optString("story", "");
                    }
                } catch (JSONException e) {
                    Gdx.app.error("DialogScreen", "Format de sauvegarde invalide; chargement comme ancien texte", e);
                }
            }
            return saved;
        } catch (IOException e) {
            Gdx.app.error("DialogScreen", "Impossible de charger la sauvegarde", e);
        }
        return null;
    }

    private static void restoreStringList(JSONArray source, List<String> destination) {
        destination.clear();
        if (source == null) return;
        for (int i = 0; i < source.length(); i++) {
            String value = source.optString(i, "").trim();
            if (!value.isEmpty()) {
                destination.add(value);
            }
        }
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
        updateSceneImageLayout(width, height);
    }

    private void updateSceneImageLayout(int screenWidth, int screenHeight) {
        float maxWidth = Math.min(1100f, screenWidth * 0.85f);
        float maxHeight = Math.min(620f, screenHeight * 0.45f);
        float imageWidth = Math.min(maxWidth, maxHeight * 16f / 9f);
        sceneImageCell.width(imageWidth).height(imageWidth * 9f / 16f);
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
        disposed = true;
        storyWorker.shutdownNow();
        imageWorker.shutdownNow();
        stage.dispose();
        skin.dispose();
        clearSceneImage();
    }
}
