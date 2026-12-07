package com.mygdx.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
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
    private final TextField userInputField;
    private final TextButton submitButton;
    private final MistralClient mistralClient;
    private boolean generating = false;

    public DialogScreen(MainGame game) {
        this.game = game;
        this.stage = new Stage(new ScreenViewport());
        this.skin = new Skin(Gdx.files.internal("skins/uiskin.json"));
        this.mistralClient = new MistralClient();

        // Zone de texte pour l'histoire (reprend la sauvegarde si elle existe)
        String initialText = loadSave();
        if (initialText == null) {
            initialText = "Bienvenue dans AI Dungeon Adventure !\nDécrivez votre héros ou la scène de départ...";
        }
        this.storyTextArea = new TextArea(initialText, skin);
        storyTextArea.setDisabled(true);
        storyTextArea.setPrefRows(15);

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
            }
        });

        // Mise en page
        Table table = new Table();
        table.setFillParent(true);
        table.center();
        table.add(new Label("Histoire Interactive", skin, "title")).colspan(3).padBottom(20).row();
        table.add(new ScrollPane(storyTextArea)).width(600).height(300).colspan(3).padBottom(20).row();
        table.add(userInputField).width(400).padRight(10);
        table.add(submitButton).padRight(10);
        table.add(resetButton);

        stage.addActor(table);
        Gdx.input.setInputProcessor(stage);
    }

    private void handleUserInput() {
        if (generating) return; // Évite les doubles clics pendant la génération
        String userInput = userInputField.getText().trim();
        if (userInput.isEmpty()) return;

        storyTextArea.appendText("\n\n> " + userInput + "\n");
        userInputField.setText("");
        setGenerating(true);
        storyTextArea.appendText("\n[Le maître du donjon réfléchit...]\n");

        // Appel API en arrière-plan pour ne pas bloquer l'interface
        final String input = userInput;
        new Thread(() -> {
            try {
                String generated = mistralClient.generateStory(input, 300);
                Gdx.app.postRunnable(() -> {
                    replaceThinking();
                    storyTextArea.appendText("\n" + generated + "\n");
                    setGenerating(false);
                    saveStory();
                });
            } catch (Exception e) {
                Gdx.app.postRunnable(() -> {
                    replaceThinking();
                    storyTextArea.appendText("\n[Erreur : impossible de générer l'histoire. Vérifiez MISTRAL_API_KEY.]\n");
                    setGenerating(false);
                });
                Gdx.app.error("DialogScreen", "Erreur Mistral API", e);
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
