package com.mygdx.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.viewport.ScreenViewport;

public class DialogScreen implements Screen {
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

        // Fond d'écran
        Texture backgroundTexture = new Texture(Gdx.files.internal("backgrounds/dialog_background.jpg"));
        Image background = new Image(backgroundTexture);
        background.setFillParent(true);
        stage.addActor(background);

        // Zone de texte pour l'histoire
        this.storyTextArea = new TextArea("Bienvenue dans AI Dungeon Adventure !\nDécrivez votre héros ou la scène de départ...", skin);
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

        // Mise en page
        Table table = new Table();
        table.setFillParent(true);
        table.center();
        table.add(new Label("Histoire Interactive", skin, "title")).colspan(2).padBottom(20).row();
        table.add(new ScrollPane(storyTextArea)).width(600).height(300).colspan(2).padBottom(20).row();
        table.add(userInputField).width(400).padRight(10);
        table.add(submitButton);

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
                    // Retire le message "réfléchit"
                    String text = storyTextArea.getText().replace("\n[Le maître du donjon réfléchit...]\n", "");
                    storyTextArea.setText(text);
                    storyTextArea.appendText("\n" + generated + "\n");
                    setGenerating(false);
                });
            } catch (Exception e) {
                Gdx.app.postRunnable(() -> {
                    String text = storyTextArea.getText().replace("\n[Le maître du donjon réfléchit...]\n", "");
                    storyTextArea.setText(text);
                    storyTextArea.appendText("\n[Erreur : impossible de générer l'histoire. Vérifiez MISTRAL_API_KEY.]\n");
                    setGenerating(false);
                });
                Gdx.app.error("DialogScreen", "Erreur Mistral API", e);
            }
        }).start();
    }

    private void setGenerating(boolean on) {
        this.generating = on;
        submitButton.setDisabled(on);
        userInputField.setDisabled(on);
    }

    @Override
    public void render(float delta) {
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
