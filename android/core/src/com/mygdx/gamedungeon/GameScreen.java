package com.mygdx.gamedungeon;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.viewport.ScreenViewport;

public class GameScreen implements Screen {
    private Stage stage;
    private TextArea storyText;
    private TextField userInput;
    private TextButton generateButton;
    private AIStoryGenerator storyGenerator;

    @Override
    public void show() {
        stage = new Stage(new ScreenViewport());
        Gdx.input.setInputProcessor(stage);

        // Initialiser les composants UI
        Skin skin = new Skin(Gdx.files.internal("skins/default/uiskin.json"));
        storyText = new TextArea("", skin);
        userInput = new TextField("", skin);
        generateButton = new TextButton("Générer une histoire", skin);

        // Positionnement
        storyText.setSize(600, 300);
        storyText.setPosition(50, 200);
        userInput.setSize(400, 50);
        userInput.setPosition(50, 100);
        generateButton.setSize(200, 50);
        generateButton.setPosition(470, 100);

        // Ajouter des listeners
        generateButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                generateStory(userInput.getText());
            }
        });

        // Ajouter les acteurs à la scène
        stage.addActor(storyText);
        stage.addActor(userInput);
        stage.addActor(generateButton);

        // Initialiser le générateur d'histoires
        storyGenerator = new AIStoryGenerator();
    }

    private void generateStory(String prompt) {
        storyText.setText("Génération en cours...");
        storyGenerator.generateStory(prompt, new AIStoryGenerator.StoryGenerationCallback() {
            @Override
            public void onSuccess(String story) {
                Gdx.app.postRunnable(() -> storyText.setText(story));
            }

            @Override
            public void onError(String error) {
                Gdx.app.postRunnable(() -> storyText.setText("Erreur : " + error));
            }
        });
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
    public void pause() {}

    @Override
    public void resume() {}

    @Override
    public void hide() {
        dispose();
    }

    @Override
    public void dispose() {
        stage.dispose();
    }
}