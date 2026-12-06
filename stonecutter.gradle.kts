plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "26.2-fabric"

stonecutter parameters {
    val (version, loader) = current.project.split('-', limit = 2)

    // Makes version- and loader-specific properties apply from `stonecutter.properties.toml`.
    properties {
        tags(version, loader)
    }

    // Adds constants for Stonecutter comments (i.e. `//? if fabric {`).
    constants {
        match(loader, "fabric", "neoforge")
    }

    swaps["mod_version"] = "\"${properties.get<String>("mod.version")}\";"

    replacements {
        // Official mappings renamed ResourceLocation to Identifier in 1.21.11.
        string(current.parsed >= "1.21.11") {
            replace("ResourceLocation", "Identifier")
        }

        // The 26.x rendering rework: HUD/screen drawing goes through the extractor.
        // Deliberately surgical: a bare "GuiGraphics" rule would also mangle
        // NeoForge's getGuiGraphics() getter, which kept its name.
        string(current.parsed >= "26.1") {
            replace(".gui.GuiGraphics;", ".gui.GuiGraphicsExtractor;")
        }
        string(current.parsed >= "26.1") {
            replace("GuiGraphics ctx", "GuiGraphicsExtractor ctx")
        }

        // 26.2 moved the current-screen field behind the Gui accessor.
        string(current.parsed >= "26.2") {
            replace("Minecraft.getInstance().screen", "Minecraft.getInstance().gui.screen()")
        }
        string(current.parsed >= "26.2") {
            replace("mc.screen", "mc.gui.screen()")
        }

        // 26.3 replaced GLFW with SDL3. Pane's own key, button and modifier numbers stay GLFW's on
        // every version, so these rules translate where game input enters Pane (see sdl/SdlInput).
        // They live here so the older targets keep compiling exactly the same source.
        string(current.parsed >= "26.3") {
            replace("org.lwjgl.glfw.GLFW", "net.ethrocky.pane.sdl.GLFW")
        }
        string(current.parsed >= "26.3") {
            replace("InputConstants.Type.KEYSYM,", "InputConstants.Type.KEYBOARD,")
        }
        string(current.parsed >= "26.3") {
            replace("InputConstants.Type.KEYSYM.getOrCreate(code)",
                "InputConstants.Type.KEYBOARD.getOrCreate(net.ethrocky.pane.sdl.SdlInput.toGameKey(code))")
        }
        string(current.parsed >= "26.3") {
            replace("PaneOverlay.keyPress(event.key(), event.modifiers(), action)",
                "PaneOverlay.keyPress(net.ethrocky.pane.sdl.SdlInput.fromGameKey(event.key()), net.ethrocky.pane.sdl.SdlInput.fromGameModifiers(event.modifiers()), action)")
        }
        string(current.parsed >= "26.3") {
            replace("PaneOverlay.mouseButton(info.button(), info.modifiers(), action)",
                "PaneOverlay.mouseButton(net.ethrocky.pane.sdl.SdlInput.fromGameButton(info.button()), net.ethrocky.pane.sdl.SdlInput.fromGameModifiers(info.modifiers()), action)")
        }
        string(current.parsed >= "26.3") {
            replace("PaneOverlay.handleWorldClick(info.button(), action)",
                "PaneOverlay.handleWorldClick(net.ethrocky.pane.sdl.SdlInput.fromGameButton(info.button()), action)")
        }
        string(current.parsed >= "26.3") {
            replace("UiEvent.Mouse.down(e.x(), e.y(), e.button(), e.modifiers())",
                "UiEvent.Mouse.down(e.x(), e.y(), net.ethrocky.pane.sdl.SdlInput.fromGameButton(e.button()), net.ethrocky.pane.sdl.SdlInput.fromGameModifiers(e.modifiers()))")
        }
        string(current.parsed >= "26.3") {
            replace("UiEvent.Mouse.up(e.x(), e.y(), e.button(), e.modifiers())",
                "UiEvent.Mouse.up(e.x(), e.y(), net.ethrocky.pane.sdl.SdlInput.fromGameButton(e.button()), net.ethrocky.pane.sdl.SdlInput.fromGameModifiers(e.modifiers()))")
        }
        // A screen's key handler reads Pane numbers from then on; vanilla's own handling gets the original.
        string(current.parsed >= "26.3") {
            replace("public boolean keyPressed(KeyEvent e) {",
                "public boolean keyPressed(KeyEvent raw) { KeyEvent e = net.ethrocky.pane.sdl.SdlInput.fromGame(raw);")
        }
        string(current.parsed >= "26.3") {
            replace("return super.keyPressed(e);", "return super.keyPressed(raw);")
        }
        // SDL only sends typed characters while text input is on: both frame paths keep it in step with focus.
        string(current.parsed >= "26.3") {
            replace("updateCursorShape(mc);", "updateCursorShape(mc); net.ethrocky.pane.sdl.SdlInput.syncTextInput();")
        }
        string(current.parsed >= "26.3") {
            replace("if (root.consumeDirty()) relayout();", "net.ethrocky.pane.sdl.SdlInput.syncTextInput(); if (root.consumeDirty()) relayout();")
        }
    }
}
