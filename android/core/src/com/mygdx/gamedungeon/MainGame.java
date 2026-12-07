package com.mygdx.gamedungeon;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.GL20;

public class MainGame extends ApplicationAdapter {
    private Screen currentScreen;

    @Override
    public void create() {
        this.currentScreen = new GameScreen();
        Gdx.input.setInputProcessor(((GameScreen) currentScreen).getStage());
    }

    @Override
    public void render() {
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        currentScreen.render(Gdx.graphics.getDeltaTime());
    }

    @Override
    public void dispose() {
        if (currentScreen != null) {
            currentScreen.dispose();
        }
    }
}