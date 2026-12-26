package com.minephone.client.pc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** Champ de saisie de l'ordinateur. */
public class PcField {
    public String value = "";
    public final String placeholder;
    public int maxLen = 200;
    public boolean digits, secret;
    public Consumer<String> onEnter;

    public PcField(String placeholder) {
        this.placeholder = placeholder;
    }

    public PcField max(int n) {
        maxLen = n;
        return this;
    }

    public boolean key(int key) {
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!value.isEmpty()) value = Screen.hasControlDown() ? "" : value.substring(0, value.length() - 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (onEnter != null) onEnter.accept(value);
            return true;
        }
        if (key == GLFW.GLFW_KEY_V && Screen.hasControlDown()) {
            for (char c : Minecraft.getInstance().keyboardHandler.getClipboard().toCharArray()) chr(c);
            return true;
        }
        return key != GLFW.GLFW_KEY_ESCAPE;
    }

    public boolean chr(char c) {
        if (c < 32 || c == '§') return true;
        if (digits && !Character.isDigit(c)) return true;
        if (value.length() < maxLen) value += c;
        return true;
    }
}
