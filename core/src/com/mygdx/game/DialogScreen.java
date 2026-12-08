package com.mygdx.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class DialogScreen implements Screen {
    private static final Path SAVE_FILE = Path.of("save_story.txt");
    // Fond uni sombre (aucune image externe nécessaire pour l'instant)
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
    private boolean generating = false;

    public DialogScreen(MainGame game) {
        this.game = game;
        this.stage = new Stage(new ScreenViewport());
        // Skin construit 100% en code : plus de dépendance aux fichiers skins/uiskin.*
        this.skin = buildSkin();
        this.mistralClient = new MistralClient();

        // Zone de texte pour l'histoire (reprend la sauvegarde si elle existe)
        String initialText = loadSave();
        if (initialText == null) {
            initialText = "Bienvenue dans AI Dungeon Adventure !\nDécrivez votre héros ou la scène de départ...";
        }
        this.storyTextArea = new TextArea(initialText, skin);
        storyTextArea.setDisabled(true);
        storyTextArea.setPrefRows(15);
        // Place le curseur à la fin pour que le texte initial soit entièrement visible
        storyTextArea.setCursorPosition(initialText.length());

        this.storyScrollPane = new ScrollPane(storyTextArea);

        // Champ de texte pour l'entrée utilisateur
        this.userInputField = new TextField("", skin);
        userInputField.setMessageText("Entrez votre choix ou une action...");

        // Bouton pour soumettre l'entrée
        this.submitButton = new TextButton("Soumettre", skin);
        submitButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                handleUserInput();
            }
        });

        // Bouton nouvelle partie
        TextButton resetButton = new TextButton("Nouvelle partie", skin);
        resetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (generating) return;
                mistralClient.resetHistory();
                storyTextArea.setText("Nouvelle partie ! Décrivez votre héros ou la scène de départ...");
                saveStory();
                scrollToBottom();
            }
        });

        // Label indiquant le backend IA réellement utilisé (évite toute confusion Ollama/Mistral)
        this.backendLabel = new Label(mistralClient.getBackendLabel(), skin);
        backendLabel.setColor(new Color(0.55f, 0.85f, 0.55f, 1f));

        // Mise en page
        Table table = new Table();
        table.setFillParent(true);
        table.center();
        table.add(new Label("Histoire Interactive", skin, "title")).colspan(3).padBottom(10).row();
        table.add(backendLabel).colspan(3).padBottom(15).row();
        table.add(storyScrollPane).width(600).height(300).colspan(3).padBottom(20).row();
        table.add(userInputField).width(400).padRight(10);
        table.add(submitButton).padRight(10);
        table.add(resetButton);

        stage.addActor(table);
        Gdx.input.setInputProcessor(stage);
    }

    /**
     * Construit le Skin entièrement en code (texture blanche 1x1 teintable + police par défaut
     * embarquée dans libGDX). Aucun fichier asset requis : uiskin.json / uiskin.atlas /
     * uiskin.png / default.fnt ne sont plus chargés.
     */
    private static Skin buildSkin() {
        Skin skin = new Skin();

        // Texture blanche 1x1, teintable à volonté pour tous les fonds
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        skin.add("white", new Texture(pixmap));
        pixmap.dispose();

        // Police par défaut fournie par libGDX (arial-15 embarqué dans le jar gdx)
        BitmapFont font = new BitmapFont();
        skin.add("default-font", font);

        Drawable buttonUp = skin.newDrawable("white", new Color(0.28f, 0.28f, 0.36f, 1f));
        Drawable buttonDown = skin.newDrawable("white", new Color(0.16f, 0.16f, 0.22f, 1f));
        Drawable fieldBg = skin.newDrawable("white", new Color(0.13f, 0.13f, 0.18f, 1f));
        Drawable cursor = skin.newDrawable("white", Color.WHITE);
        Drawable selection = skin.newDrawable("white", new Color(0.30f, 0.50f, 0.85f, 0.6f));

        // Labels
        skin.add("default", new Label.LabelStyle(font, Color.WHITE));
        skin.add("title", new Label.LabelStyle(font, new Color(0.95f, 0.85f, 0.45f, 1f)));

        // Boutons texte
        TextButton.TextButtonStyle textButtonStyle = new TextButton.TextButtonStyle(buttonUp, buttonDown, buttonUp, font);
        textButtonStyle.fontColor = Color.WHITE;
        skin.add("default", textButtonStyle);

        // Champ de saisie — TextArea réutilise ce même style (TextField.TextFieldStyle),
        // il n'existe pas de classe TextArea.TextAreaStyle dans libGDX.
        TextField.TextFieldStyle textFieldStyle = new TextField.TextFieldStyle(font, Color.WHITE, cursor, selection, fieldBg);
        skin.add("default", textFieldStyle);

        // ScrollPane
        ScrollPane.ScrollPaneStyle scrollPaneStyle = new ScrollPane.ScrollPaneStyle();
        scrollPaneStyle.background = skin.newDrawable("white", new Color(0.10f, 0.10f, 0.14f, 0.9f));
        skin.add("default", scrollPaneStyle);

        return skin;
    }

    /** Fait défiler la zone d'histoire jusqu'en bas (la réponse la plus récente). */
    private void scrollToBottom() {
        Gdx.app.postRunnable(() -> {
            // Désactive le ScrollPane pour éviter les conflits de rafraîchissement
            storyScrollPane.setScrollingDisabled(true, true);
            // Force la mise à jour du curseur à la fin du texte
            storyTextArea.setCursorPosition(storyTextArea.getText().length());
            // Rafraîchit le texte du TextArea
            String currentText = storyTextArea.getText();
            storyTextArea.setText("");
            storyTextArea.setText(currentText);
            // Valide les changements dans le ScrollPane
            storyScrollPane.validate();
            storyScrollPane.layout();
            // Définit le scroll à la position maximale (bas)
            storyScrollPane.setScrollY(storyScrollPane.getMaxY());
            // Réactive le ScrollPane
            storyScrollPane.setScrollingDisabled(false, false);
        });
    }

    private void handleUserInput() {
        if (generating) return; // Évite les doubles clics pendant la génération
        String userInput = userInputField.getText().trim();
        if (userInput.isEmpty()) return;

        storyTextArea.appendText("\n\n> " + userInput + "\n");
        userInputField.setText("");
        setGenerating(true);
        storyTextArea.appendText("\n[Le maître du donjon réfléchit...]\n");
        scrollToBottom();
        saveStory(); // Sauvegarde déjà la saisie du joueur

        // Appel IA en arrière-plan pour ne pas bloquer l'interface
        final String input = userInput;
        new Thread(() -> {
            try {
                String generated = mistralClient.generateStory(input, 300);
                Gdx.app.log("DialogScreen", "Réponse Ollama reçue : " + generated.length() + " caractères. Aperçu : "
                        + generated.substring(0, Math.min(120, generated.length())).replace("\n", " "));
                Gdx.app.postRunnable(() -> {
                    replaceThinking();
                    storyTextArea.appendText("\n" + generated + "\n");
                    scrollToBottom();
                    setGenerating(false);
                    saveStory();
                    Gdx.app.log("DialogScreen", "Réponse ajoutée à l'UI et sauvegardée.");
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : e.toString();
                // Tronque le message d'erreur pour qu'il reste lisible dans la zone de texte
                if (msg.length() > 400) msg = msg.substring(0, 400) + "...";
                final String errorMsg = msg;
                Gdx.app.postRunnable(() -> {
                    replaceThinking();
                    storyTextArea.appendText("\n[Erreur IA : " + errorMsg + "]\n");
                    scrollToBottom();
                    setGenerating(false);
                    saveStory(); // Sauvegarde aussi le chemin d'erreur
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
            Gdx.app.log("DialogScreen", "Sauvegarde écrite dans " + SAVE_FILE.toAbsolutePath()
                    + " (" + storyTextArea.getText().length() + " caractères)");
        } catch (IOException e) {
            Gdx.app.error("DialogScreen", "Impossible de sauvegarder la partie", e);
        }
    }

    private String loadSave() {
        try {
            if (Files.exists(SAVE_FILE)) {
                return Files.readString(SAVE_FILE);
            }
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
        stage.draw();
    }

    @Override
    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(stage);
        // Au chargement, affiche la fin de la sauvegarde (là où l'histoire en est)
        Gdx.app.postRunnable(this::scrollToBottom);
    }

    @Override
    public void hide() {}

    @Override
    public void pause() {}

    @Override
    public void resume() {}

    @Override
    public void dispose() {
        stage.dispose();
        skin.dispose();
    }
}